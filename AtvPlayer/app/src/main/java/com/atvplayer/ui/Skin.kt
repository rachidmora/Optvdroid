package com.atvplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.atvplayer.LiveSubs
import com.atvplayer.MainViewModel
import com.atvplayer.PlayerController
import com.atvplayer.data.Channel
import com.atvplayer.data.satPosition
import kotlinx.coroutines.delay

private val Hair = Color(0x1AFFFFFF)

/** Ligne de la liste (style MetrixHD / Enigma2) : chaîne | maintenant | ensuite. Curseur = bleu plein. */
@Composable
fun SkinRow(
    vm: MainViewModel, ch: Channel, selected: Boolean, playing: Boolean, nowSec: Long,
    fav: Boolean, onFav: () -> Unit, onClick: () -> Unit,
) {
    val now = vm.now[ch.key]
    val next = vm.next[ch.key]
    val e = vm.enc[ch.key]
    LaunchedEffect(ch.key, vm.selected?.ref) { vm.ensureEpg(ch) }
    val sub = if (selected) Color(0xFFE6F2FA) else Pal.Muted
    Column(Modifier.fillMaxWidth().background(if (selected) Pal.Accent else Color.Transparent).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().height(76.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (playing && !selected) "▶" else "", color = Pal.Accent, fontSize = 11.sp, modifier = Modifier.width(14.dp))
            Text("${ch.number}", color = if (playing && !selected) Pal.Accent else Color.White, fontSize = 20.sp, fontWeight = FontWeight.Light, modifier = Modifier.width(44.dp))
            Picon(vm.api, ch, Modifier.size(width = 104.dp, height = 62.dp))
            Spacer(Modifier.width(14.dp))
            // Chaîne
            Row(Modifier.weight(0.95f), verticalAlignment = Alignment.CenterVertically) {
                if (e == 'g' || e == 'w') { Coin(e == 'g', 16.dp); Spacer(Modifier.width(6.dp)) }
                Text(ch.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // Maintenant
            Column(Modifier.weight(1.35f).padding(end = 14.dp)) {
                Row {
                    Text(now?.title ?: "—", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Light, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (now != null) Text("${fmtTime(now.begin)} – ${fmtTime(now.end)}", color = sub, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
                }
                Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(3.dp).background(Color(0x40FFFFFF))) {
                    Box(Modifier.fillMaxWidth(now?.progress(nowSec) ?: 0f).height(3.dp).background(if (selected) Color.White else Pal.Accent))
                }
            }
            // Ensuite
            Column(Modifier.weight(1f).padding(end = 6.dp)) {
                if (next != null) {
                    Text(next.title, color = Color(0xFFD6DADF), fontSize = 14.sp, fontWeight = FontWeight.Light, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${fmtTime(next.begin)} – ${fmtTime(next.end)}", color = sub, fontSize = 12.sp)
                }
            }
            Icon(if (fav) Icons.Filled.Star else Icons.Outlined.StarBorder, "Favori", tint = if (fav) Pal.Amber else sub,
                modifier = Modifier.size(40.dp).clickable(onClick = onFav).padding(9.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hair))
    }
}

@Composable
private fun OutBox(text: String, on: Boolean = true, color: Color = Color.White) {
    Box(Modifier.padding(start = 8.dp).border(1.dp, if (on) color else Color(0x55FFFFFF)).padding(horizontal = 7.dp, vertical = 2.dp)) {
        Text(text, color = if (on) color else Color(0x66FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
    }
}

/** Barre d'infos (style MetrixHD) : panneau noir translucide en bas, bandeau des touches couleur dessous. */
@Composable
fun SkinInfoBar(
    vm: MainViewModel, ch: Channel, nowSec: Long, c: PlayerController, live: LiveSubs,
    onRed: () -> Unit, onGreen: () -> Unit, onYellow: () -> Unit, onBlue: () -> Unit, onList: () -> Unit,
) {
    val now = vm.now[ch.key]
    val next = vm.next[ch.key]
    val poster = now?.title?.let { vm.posters[it] }
    LaunchedEffect(now?.title) { now?.title?.let { vm.ensurePoster(it) } }
    val info = live.info
    val e = vm.enc[ch.key]
    val crypted = info?.crypted ?: (e == 'g' || e == 'w')
    val q = when {
        c.videoHeight >= 2000 -> "4K"; c.videoHeight >= 700 -> "HD"; c.videoHeight > 0 -> "SD"
        else -> qualityOf(ch.name) ?: ""
    }
    var rate by remember(ch.ref) { mutableStateOf(0f) }
    LaunchedEffect(ch.ref) {
        var last = live.bytes(); var t = System.currentTimeMillis()
        while (true) {
            delay(1500)
            val b = live.bytes(); val tt = System.currentTimeMillis()
            if (tt > t) rate = (b - last) * 8f / 1_000_000f / ((tt - t) / 1000f)
            last = b; t = tt
        }
    }
    Column(Modifier.fillMaxWidth()) {
        // Affiche TMDB posée sur le bord de la barre
        if (poster != null) {
            AsyncImage(model = poster, contentDescription = now?.title, contentScale = ContentScale.Crop,
                modifier = Modifier.padding(start = 34.dp, bottom = 10.dp).size(width = 112.dp, height = 168.dp).border(1.dp, Pal.Accent))
        }
        Row(Modifier.fillMaxWidth().background(Pal.Bar).padding(start = 33.dp, end = 34.dp, top = 18.dp, bottom = 16.dp)) {
            Picon(vm.api, ch, Modifier.size(width = 220.dp, height = 132.dp).align(Alignment.CenterVertically))
            Spacer(Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.background(Pal.Accent).padding(horizontal = 9.dp, vertical = 3.dp)) { Text("${ch.number}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.width(14.dp))
                    Text(ch.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (q.isNotEmpty()) OutBox(q)
                    OutBox("AC3", info?.ac3 == true)
                    OutBox("TXT", info?.ttx == true)
                    OutBox("SUB", info?.dvbSub == true || info?.ttx == true)
                    if (crypted) OutBox("$", true, if (c.videoReady || e == 'g') Pal.Amber else Color(0xFFD9DDE6))
                }
                Text(now?.title ?: "Pas d'informations EPG", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                if (now != null) {
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtTime(now.begin), color = Color.White, fontSize = 14.sp)
                        Box(Modifier.weight(1f).padding(horizontal = 14.dp).height(6.dp).background(Color(0x40FFFFFF))) {
                            Box(Modifier.fillMaxWidth(now.progress(nowSec)).height(6.dp).background(Pal.Accent))
                        }
                        Text(fmtTime(now.end), color = Color.White, fontSize = 14.sp)
                        Text("   +${now.remainingMin(nowSec)} min", color = Pal.Muted, fontSize = 14.sp)
                    }
                    if (now.description.isNotBlank()) Text(now.description, color = Color(0xFFD0D4DA), fontSize = 14.sp, fontWeight = FontWeight.Light, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (next != null) {
                        Text(fmtTime(next.begin), color = Pal.Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("  ${next.title}", color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Text("  · ${next.duration / 60} min", color = Pal.Muted, fontSize = 14.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    val cas = info?.cas
                    val line = listOfNotNull(
                        when { cas == null -> null; cas.isEmpty() -> "En clair"; else -> cas.joinToString(" / ") },
                        satPosition(ch.ref), if (rate > 0.05f) "%.1f Mb/s".format(rate) else null,
                    ).joinToString("  ·  ")
                    Text(line, color = if (cas != null && cas.isEmpty()) Color(0xFF4CAF2E) else Pal.Muted, fontSize = 13.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.Black).navigationBarsPadding().padding(horizontal = 34.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ColorKeys(onRed, onGreen, onYellow, onBlue)
            Spacer(Modifier.weight(1f))
            Text("OK  Liste", color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onList).padding(8.dp))
        }
    }
}
