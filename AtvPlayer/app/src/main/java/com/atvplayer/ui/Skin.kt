package com.atvplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atvplayer.LiveSubs
import com.atvplayer.MainViewModel
import com.atvplayer.PlayerController
import com.atvplayer.data.Channel
import com.atvplayer.data.satPosition
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ligne de chaîne : numéro, logo, nom + $, émission en cours en bleu. */
@Composable
fun SkinRow(vm: MainViewModel, ch: Channel, playing: Boolean, modifier: Modifier = Modifier, showProgress: Boolean = false, nowSec: Long = 0L, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    val now = vm.now[ch.key]
    val next = vm.next[ch.key]
    val e = vm.enc[ch.key]
    LaunchedEffect(ch.key, vm.selected?.ref) { vm.ensureEpg(ch) }
    Row(
        modifier.fillMaxWidth()
            .background(if (playing) Brush.horizontalGradient(listOf(Color(0x593F8CFF), Color(0x0F3F8CFF))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (showProgress) 8.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${ch.number}", color = if (playing) Color.White else Pal.Muted, fontSize = 17.sp, modifier = Modifier.width(34.dp))
        Picon(vm.api, ch, Modifier.size(width = 62.dp, height = 40.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (e == 'g' || e == 'w') { Coin(e == 'g'); Spacer(Modifier.width(7.dp)) }
                Text(ch.name, color = Pal.Text, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(now?.title ?: "—", color = Pal.Accent, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showProgress && now != null) {
                Box(Modifier.padding(top = 4.dp, bottom = 2.dp).fillMaxWidth(0.8f).height(4.dp).background(Color(0x29FFFFFF))) {
                    Box(Modifier.fillMaxWidth(now.progress(nowSec)).height(4.dp).background(Pal.Accent))
                }
                if (next != null) Text("${fmtTime(next.begin)}  ${next.title}", color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}

/** Liste de zapping : la chaîne en cours et ses voisines, à gauche, quand on change de chaîne. */
@Composable
fun ZapList(vm: MainViewModel, nowSec: Long, modifier: Modifier = Modifier) {
    val list = vm.channels
    val cur = list.indexOfFirst { it.ref == vm.current?.ref }
    if (cur < 0) return
    val state = rememberLazyListState()
    LaunchedEffect(cur) { state.scrollToItem((cur - 3).coerceAtLeast(0)) }
    Box(modifier.width(330.dp).fillMaxHeight(0.82f).clip(RoundedCornerShape(8.dp)).background(Pal.Panel)) {
        LazyColumn(state = state) {
            items(list, key = { it.ref + it.number }) { ch -> SkinRow(vm, ch, ch.ref == vm.current?.ref) { vm.play(ch) } }
        }
    }
}

private val dateFmt = SimpleDateFormat("EEE d MMM", Locale.getDefault())

@Composable
private fun Ico(text: String, bright: Boolean = true, big: Boolean = false) {
    Text(text, color = if (bright) Color(0xFFE8EBF2) else Color(0xFF5E6675), fontSize = if (big) 20.sp else 15.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun IcoBox(on: Boolean, label: String) {
    Box(Modifier.padding(horizontal = 4.dp).border(2.dp, if (on) Color(0xFFCFD3DC) else Color(0xFF5E6675), RoundedCornerShape(2.dp)).padding(horizontal = 3.dp)) {
        Text(label, color = if (on) Color(0xFFE8EBF2) else Color(0xFF5E6675), fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/** Grande barre d'infos en bas, comme sur un récepteur Enigma2. */
@Composable
fun SkinInfoBar(
    vm: MainViewModel, ch: Channel, nowSec: Long, c: PlayerController, live: LiveSubs,
    onRed: () -> Unit, onGreen: () -> Unit, onYellow: () -> Unit, onBlue: () -> Unit, onList: () -> Unit,
) {
    val now = vm.now[ch.key]
    val next = vm.next[ch.key]
    val info = live.info
    val e = vm.enc[ch.key]
    val crypted = info?.crypted ?: (e == 'g' || e == 'w')
    val q = when {
        c.videoHeight >= 2000 -> "4K"
        c.videoHeight >= 700 -> "HD"
        c.videoHeight > 0 -> "SD"
        else -> qualityOf(ch.name) ?: ""
    }
    val sat = satPosition(ch.ref)
    // Débit du flux (Mb/s), mesuré sur le relais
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
    Column(Modifier.navigationBarsPadding().padding(horizontal = 30.dp).padding(bottom = 8.dp, top = 8.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))) {
            // Bandeau du titre
            Row(Modifier.fillMaxWidth().background(Pal.Bar).padding(start = 320.dp, end = 22.dp).height(50.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ch.name, color = Color.White, fontSize = 30.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (q.isNotEmpty()) Ico(q, true, true)
                Ico("AC3", info?.ac3 == true)
                IcoBox(info?.ttx == true, "T")
                IcoBox(info?.dvbSub == true || (info?.ttx == true), "S")
                Icon(Icons.Default.Lock, null, tint = if (crypted) Color(0xFFCFD3DC) else Color(0xFF5E6675), modifier = Modifier.size(16.dp).padding(horizontal = 0.dp))
                if (crypted) Text("$", color = if (c.videoReady || e == 'g') Pal.Amber else Color(0xFFD9DDE6), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 6.dp))
                Icon(Icons.Default.Wifi, null, tint = if (c.videoReady) Pal.Amber else Color(0xFF5E6675), modifier = Modifier.size(22.dp))
            }
            Row(Modifier.fillMaxWidth().background(Pal.Surface.copy(alpha = 0.93f)).height(112.dp)) {
                // Numéro + logo
                Row(Modifier.width(300.dp).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF262B38), Color(0xFF171A22)))).padding(start = 22.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${ch.number}", color = Color.White, fontSize = 44.sp)
                    Spacer(Modifier.width(18.dp))
                    Picon(vm.api, ch, Modifier.size(width = 92.dp, height = 58.dp))
                }
                Column(Modifier.weight(1f).padding(start = 22.dp, end = 22.dp, top = 10.dp)) {
                    Row {
                        Column(Modifier.weight(1f).padding(end = 24.dp)) {
                            Text(now?.title ?: "Pas d'informations EPG", color = Pal.Accent, fontSize = 25.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(5.dp).background(Color(0x2EFFFFFF))) {
                                Box(Modifier.fillMaxWidth(now?.progress(nowSec) ?: 0f).height(5.dp).background(Pal.Accent))
                            }
                            Text(next?.title ?: now?.shortDesc.orEmpty(), color = Pal.Muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(Modifier.width(150.dp), horizontalAlignment = Alignment.End) {
                            if (now != null) {
                                Text("${fmtTime(now.begin)} ~ ${fmtTime(now.end)}", color = Pal.Accent, fontSize = 16.sp)
                                Text("${now.remainingMin(nowSec)} Min", color = Pal.Accent, fontSize = 16.sp)
                            }
                            if (next != null) Text("${fmtTime(next.begin)} ~ ${fmtTime(next.end)}", color = Pal.Muted, fontSize = 16.sp)
                        }
                        Column(Modifier.width(120.dp), horizontalAlignment = Alignment.End) {
                            Text(fmtTime(nowSec), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text(dateFmt.format(Date(nowSec * 1000)), color = Color(0xFFDFE3EC), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        val cas = info?.cas
                        Text(
                            when { cas == null -> ""; cas.isEmpty() -> "En clair"; else -> cas.joinToString(" / ") },
                            color = if (cas != null && cas.isEmpty()) Color(0xFF3CB46A) else Color(0xFFCFD4DF), fontSize = 16.sp, modifier = Modifier.weight(1f),
                        )
                        Text(listOfNotNull(sat, if (rate > 0.05f) "%.1f Mb/s".format(rate) else null).joinToString("   ·   "), color = Color(0xFFCFD4DF), fontSize = 15.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable(onClick = onList).padding(6.dp)) { Text("☰  CHAÎNES", color = Color(0xFFE9ECF3), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.weight(1f))
            ColorKeys(onRed, onGreen, onYellow, onBlue)
        }
    }
}
