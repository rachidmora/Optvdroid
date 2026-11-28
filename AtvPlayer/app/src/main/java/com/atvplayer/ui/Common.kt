package com.atvplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.atvplayer.data.Channel
import com.atvplayer.data.OpenWebIfApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val hm = SimpleDateFormat("HH:mm", Locale.getDefault())
fun fmtTime(sec: Long): String = hm.format(Date(sec * 1000))

/** Picon avec plusieurs URL de secours ; affiche les initiales si aucune n'existe. */
@Composable
fun Picon(api: OpenWebIfApi, ch: Channel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val urls = remember(ch.ref, api) { api.piconUrls(ch) }
    var idx by remember(ch.ref, api) { mutableIntStateOf(0) }
    Box(modifier.clip(RoundedCornerShape(9.dp)).background(Pal.TileBrush), contentAlignment = Alignment.Center) {
        if (idx < urls.size) {
            val url = urls[idx]
            val req = remember(url, api) {
                ImageRequest.Builder(ctx).data(url)
                    .apply { api.authHeader?.let { addHeader("Authorization", it) } }
                    .crossfade(true).build()
            }
            AsyncImage(
                model = req, contentDescription = ch.name,
                modifier = Modifier.fillMaxSize().padding(4.dp),
                contentScale = ContentScale.Fit,
                onError = { idx++ },
            )
        } else {
            Text(ch.name.filter { it.isLetterOrDigit() }.take(3).uppercase(), color = Pal.Accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

val KeyRed = Color(0xFFE04848)
val KeyGreen = Color(0xFF3CB46A)
val KeyYellow = Color(0xFFE1B52E)
val KeyBlue = Color(0xFF2F7FE0)

/** Les 4 touches couleur, comme sur un récepteur : pastille de couleur + libellé. */
@Composable
fun ColorKeys(
    onRed: () -> Unit, onGreen: () -> Unit, onYellow: () -> Unit, onBlue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        ColorKey(KeyRed, "AUDIO", onRed)
        ColorKey(KeyGreen, "SOUS-TITRES", onGreen)
        ColorKey(KeyYellow, "IMAGE", onYellow)
        ColorKey(KeyBlue, "QUALITÉ", onBlue)
    }
}

@Composable
private fun ColorKey(color: Color, label: String, onClick: () -> Unit) {
    Row(Modifier.clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 40.dp, height = 14.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color(0xFFE9ECF3), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
    }
}

/** Pastille « $ » des chaînes cryptées : dorée = lue sans problème, blanche = cryptée et non déchiffrée. */
@Composable
fun Coin(ok: Boolean, size: androidx.compose.ui.unit.Dp = 19.dp) {
    val c = if (ok) Pal.Amber else Color(0xFFD9DDE6)
    Box(Modifier.size(size).border(2.dp, c, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
        Text("$", color = c, fontSize = (size.value * 0.6f).sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** Petit badge (HD, SUB…) */
@Composable
fun Badge(text: String, highlight: Boolean = false) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp))
            .then(if (highlight) Modifier.background(Pal.Accent) else Modifier.border(1.dp, Color(0x47FFFFFF), RoundedCornerShape(6.dp)))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) { Text(text, color = if (highlight) Color(0xFF04121A) else Color(0xFFD7DEF0), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp) }
}

fun qualityOf(name: String): String? = when {
    Regex("\\b(4k|uhd)\\b", RegexOption.IGNORE_CASE).containsMatchIn(name) -> "4K"
    Regex("\\b(hd|fhd)\\b", RegexOption.IGNORE_CASE).containsMatchIn(name) -> "HD"
    else -> null
}
