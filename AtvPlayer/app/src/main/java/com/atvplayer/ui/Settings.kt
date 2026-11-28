package com.atvplayer.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atvplayer.Aspect
import com.atvplayer.Deint
import com.atvplayer.MainViewModel
import com.atvplayer.PlayerController
import com.atvplayer.data.ImageSettings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

sealed class SItem(val label: String, val hint: String)
class SHeader(label: String) : SItem(label, "")
class SChoice(label: String, val value: () -> String, hint: String = "", val step: (Int) -> Unit) : SItem(label, hint)
class SText(label: String, val value: () -> String, val secret: Boolean = false, val number: Boolean = false, hint: String = "", val onSet: (String) -> Unit) : SItem(label, hint)
class SInfo(label: String, val value: () -> String, hint: String = "") : SItem(label, hint)

private val SECTIONS = listOf("Image et qualité" to Icons.Default.Tune, "Audio" to Icons.Default.VolumeUp, "Sous-titres" to Icons.Default.ClosedCaption,
    "Récepteur" to Icons.Default.Tv, "Apparence" to Icons.Default.Palette)

private fun f2(v: Float) = "%.2f".format(v).replace('.', ',')
private fun stepF(cur: Float, d: Int, st: Float, lo: Float, hi: Float) = (((cur + d * st) * 100).roundToInt() / 100f).coerceIn(lo, hi)
private fun <T> cyc(l: List<T>, cur: T, d: Int): T { val i = l.indexOf(cur).coerceAtLeast(0); return l[((i + d) % l.size + l.size) % l.size] }

private val LANGS = listOf("" to "Original de la chaîne", "ar" to "العربية", "en" to "English", "fr" to "Français", "de" to "Deutsch", "es" to "Español", "tr" to "Türkçe")

private fun itemsOf(sec: Int, vm: MainViewModel, c: PlayerController, version: String): List<SItem> {
    val live = c.live
    val cfg = vm.config
    return when (sec) {
        0 -> listOfNotNull(
            SHeader("IMAGE · TOUTES LES CHAÎNES"),
            SChoice("Saturation", { f2(c.image.saturation) }) { d -> c.updateImage(c.image.copy(saturation = stepF(c.image.saturation, d, .05f, 0f, 2f))) },
            SChoice("Contraste", { f2(c.image.contrast) }) { d -> c.updateImage(c.image.copy(contrast = stepF(c.image.contrast, d, .02f, .5f, 1.5f))) },
            SChoice("Luminosité", { "%+.2f".format(c.image.brightness).replace('.', ',') }) { d -> c.updateImage(c.image.copy(brightness = stepF(c.image.brightness, d, .02f, -.5f, .5f))) },
            SInfo("Appliquer à toutes les chaînes", { "Oui" }, "Les réglages d'image sont mémorisés pour toutes les chaînes."),
            SHeader("QUALITÉ VIDÉO"),
            SChoice("Netteté", { f2(c.vlcSharpen) }, "Netteté VLC (recommandée). Appliquée après une courte pause : la chaîne se relance.") { d -> c.previewVlcSharpen(stepF(c.vlcSharpen, d, .1f, 0f, 2f)) },
            if (c.sharpnessSupported) SChoice("Netteté GPU (Android 13+)", { f2(c.image.sharpness) }) { d -> c.updateImage(c.image.copy(sharpness = stepF(c.image.sharpness, d, .1f, 0f, 2f))) }
            else SInfo("Netteté GPU", { "Android 13 requis" }),
            SChoice("Désentrelacement", { c.deint.label }, "Relance la chaîne.") { d -> c.changeDeint(cyc(Deint.values().toList(), c.deint, d)) },
            SChoice("Décodage", { if (c.hardware) "Matériel" else "Logiciel" }, "Relance la chaîne. Si l'image est floue, la source (flux du récepteur) est peut-être en basse résolution.") { c.changeHardware(!c.hardware) },
            SChoice("Format d'image", { c.aspect.label }) { d -> c.changeAspect(cyc(Aspect.values().toList(), c.aspect, d)) },
        )
        1 -> listOf(
            SHeader("AUDIO"),
            SChoice("Langue audio préférée", { LANGS.first { it.first == c.audioLang }.second }, "Choisie automatiquement sur chaque chaîne si elle existe.") { d ->
                c.changeAudioLang(cyc(LANGS.map { it.first }, c.audioLang, d))
            },
            SInfo("Si absente", { "Original de la chaîne" }),
            SChoice("Synchro audio (source IP)", { "%+.1f s".format(c.audioDelayMs / 1000f).replace('.', ',') }) { d -> c.setAudioDelay(c.audioDelayMs + d * 100) },
            SInfo("Pistes de la chaîne", { "${c.audioTracks.size}" }, "Touche rouge sur l'image : choix de la piste et des sources audio IP."),
        )
        2 -> listOf(
            SHeader("TRADUCTION EN DIRECT (DEEPL)"),
            SChoice("Traduction en direct", { if (live.enabled) "Oui" else "Non" }, "Télétexte (ARD, ZDF…) et sous-titres DVB (France 2…) : lus dans le flux, traduits par DeepL.") { live.changeEnabled(!live.enabled); c.restart() },
            SText("Clé DeepL", { live.apiKey.ifBlank { "—" } }, secret = true, hint = "Se termine par :fx si la clé est gratuite.") { live.changeKey(it); c.restart() },
            SChoice("Langue de traduction", { when (live.target) { "AR" -> "العربية"; "FR" -> "Français"; else -> "English" } }) { d -> live.changeTarget(cyc(listOf("AR", "FR", "EN-GB"), live.target, d)) },
            SChoice("Synchro", { "%.1f s".format(live.delayMs / 1000f).replace('.', ',') }, "+ si la traduction apparaît avant l'image.") { d -> live.changeDelay((live.delayMs + d * 100).coerceIn(0, 12000)) },
            SChoice("Afficher le texte d'origine", { if (live.showOriginal) "Oui" else "Non" }) { live.changeShowOriginal(!live.showOriginal) },
            SText("Page télétexte", { if (live.page != 0) "%X".format(live.page) else "Auto" }, number = true, hint = "Vide = automatique. Exemple : 150.") { live.changePage(it.toIntOrNull(16) ?: 0); c.restart() },
            SInfo("État", { live.status.ifBlank { "—" } }),
        )
        3 -> listOf(
            SHeader("RÉCEPTEUR OPENWEBIF"),
            SText("Adresse IP", { cfg.host.ifBlank { "—" } }, hint = "Exemple : 192.168.1.20") { vm.saveConfig(cfg.copy(host = it.trim())) },
            SText("Port web", { "${cfg.httpPort}" }, number = true) { vm.saveConfig(cfg.copy(httpPort = it.toIntOrNull() ?: 80)) },
            SText("Port streaming", { "${cfg.streamPort}" }, number = true) { vm.saveConfig(cfg.copy(streamPort = it.toIntOrNull() ?: 8001)) },
            SText("Utilisateur", { cfg.user.ifBlank { "—" } }) { vm.saveConfig(cfg.copy(user = it.trim())) },
            SText("Mot de passe", { if (cfg.pass.isBlank()) "—" else "••••••" }, secret = true) { vm.saveConfig(cfg.copy(pass = it)) },
            SHeader("POSTERS"),
            SText("Clé TMDB (optionnel)", { cfg.tmdbKey.ifBlank { "—" } }, hint = "Sans clé, une recherche d'affiches sans clé est utilisée.") { vm.saveConfig(cfg.copy(tmdbKey = it.trim())) },
        )
        else -> listOf(
            SHeader("AFFICHAGE"),
            SChoice("Taille de l'interface (DPI)", { "${(vm.uiScale * 100).roundToInt()} %" }, "Agrandit ou réduit tous les textes et panneaux.") { d -> vm.changeUiScale(stepF(vm.uiScale, d, .05f, .6f, 1.6f)) },
            SInfo("Version de l'application", { version }),
        )
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, c: PlayerController, startSection: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val version = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Exception) { "" } }
    var sec by remember { mutableIntStateOf(startSection) }
    var idx by remember { mutableIntStateOf(1) }
    var peek by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SText?>(null) }
    val its = itemsOf(sec, vm, c, version)
    val sel = idx.coerceIn(0, its.lastIndex)
    val clock by produceState(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) {
        while (true) { delay(10_000); value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    }
    // La netteté VLC relance la chaîne : on attend que la valeur se stabilise
    LaunchedEffect(c.vlcSharpen) { delay(1200); if (c.vlcSharpen != vm.prefs.vlcSharpen) c.changeVlcSharpen(c.vlcSharpen) }

    fun move(d: Int) {
        val l = itemsOf(sec, vm, c, version)
        var i = idx.coerceIn(0, l.lastIndex)
        repeat(l.size) { i = ((i + d) % l.size + l.size) % l.size; if (l[i] !is SHeader) { idx = i; return } }
    }
    fun resetSection() {
        when (sec) {
            0 -> { c.updateImage(ImageSettings(sharpness = c.image.sharpness)); c.changeAspect(Aspect.Fit) }
            1 -> c.changeAudioLang("")
            2 -> c.live.changeDelay(1500)
            4 -> vm.changeUiScale(1f)
        }
    }
    DisposableEffect(Unit) {
        vm.settingsKeys = h@{ code ->
            val l = itemsOf(sec, vm, c, version)
            val cur = l.getOrNull(idx.coerceIn(0, l.lastIndex))
            when (code) {
                KeyEvent.KEYCODE_DPAD_DOWN -> { move(+1); true }
                KeyEvent.KEYCODE_DPAD_UP -> { move(-1); true }
                KeyEvent.KEYCODE_DPAD_LEFT -> { (cur as? SChoice)?.step?.invoke(-1); true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { (cur as? SChoice)?.step?.invoke(+1); true }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { when (cur) { is SChoice -> cur.step(+1); is SText -> editing = cur; else -> {} }; true }
                KeyEvent.KEYCODE_CHANNEL_UP -> { sec = (sec + 1) % SECTIONS.size; idx = 1; true }
                KeyEvent.KEYCODE_CHANNEL_DOWN -> { sec = (sec + SECTIONS.size - 1) % SECTIONS.size; idx = 1; true }
                KeyEvent.KEYCODE_PROG_RED -> { resetSection(); true }
                KeyEvent.KEYCODE_PROG_YELLOW -> { peek = !peek; true }
                KeyEvent.KEYCODE_PROG_GREEN, KeyEvent.KEYCODE_PROG_BLUE, KeyEvent.KEYCODE_MENU -> { onClose(); true }
                else -> true
            }
        }
        onDispose { vm.settingsKeys = null }
    }
    BackHandler { if (peek) peek = false else onClose() }

    if (peek) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { peek = false } })
        return
    }

    Column(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { }}.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(74.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Réglages", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light, modifier = Modifier.width(300.dp).padding(start = 22.dp))
            Text(SECTIONS[sec].first, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 22.dp))
            Text(clock, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(end = 30.dp))
        }
        Row(Modifier.weight(1f)) {
            // Menu
            Column(Modifier.width(300.dp).fillMaxHeight()) {
                SECTIONS.forEachIndexed { i, (name, icon) ->
                    val on = i == sec
                    Row(Modifier.fillMaxWidth().height(58.dp).background(if (on) Pal.Accent else Color.Transparent).clickable { sec = i; idx = 1 }.padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp))
                        Text(name, color = Color.White, fontSize = 18.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1AFFFFFF)))
                }
            }
            // Options
            val ls = rememberLazyListState()
            LaunchedEffect(sel, sec) { ls.animateScrollToItem((sel - 3).coerceAtLeast(0)) }
            LazyColumn(Modifier.weight(1.5f).fillMaxHeight().background(Color(0xFF101010)), state = ls) {
                itemsIndexed(its) { i, it ->
                    when (it) {
                        is SHeader -> Text(it.label, color = Pal.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF161616)).padding(horizontal = 20.dp, vertical = 13.dp))
                        else -> SettingRow(it, i == sel, { idx = i }, { d -> (it as? SChoice)?.step?.invoke(d) }) {
                            idx = i; when (it) { is SText -> editing = it; is SChoice -> it.step(+1); else -> {} }
                        }
                    }
                }
            }
            // Aide
            Column(Modifier.weight(1f).fillMaxHeight().padding(24.dp)) {
                val h = its.getOrNull(sel)?.hint.orEmpty()
                Text(its.getOrNull(sel)?.label.orEmpty(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                if (h.isNotBlank()) Text(h, color = Pal.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp), lineHeight = 21.sp)
                Spacer(Modifier.weight(1f))
                Text("▲▼ choisir   ◀▶ modifier   OK valider   CH± section", color = Pal.Muted, fontSize = 12.sp)
            }
        }
        Row(Modifier.fillMaxWidth().background(Color(0xFF050505)).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            ColorKey(KeyRed, "Défaut") { resetSection() }
            ColorKey(KeyGreen, "Enregistrer") { onClose() }
            ColorKey(KeyYellow, "Aperçu") { peek = true }
            ColorKey(KeyBlue, "Quitter") { onClose() }
        }
    }

    editing?.let { item ->
        var text by remember(item) { mutableStateOf(if (item.secret) "" else item.value().let { v -> if (v == "—" || v == "Auto") "" else v }) }
        AlertDialog(
            onDismissRequest = { editing = null }, containerColor = Color(0xFF181818),
            title = { Text(item.label, color = Color.White) },
            text = {
                OutlinedTextField(text, { text = it }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = if (item.number) KeyboardType.Number else KeyboardType.Text),
                    visualTransformation = if (item.secret && item.label.contains("passe", true)) PasswordVisualTransformation() else VisualTransformation.None)
            },
            confirmButton = { TextButton({ item.onSet(text); editing = null }) { Text("Enregistrer") } },
            dismissButton = { TextButton({ editing = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun SettingRow(it: SItem, selected: Boolean, onSelect: () -> Unit, onStep: (Int) -> Unit, onActivate: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(if (selected) Pal.Accent else Color.Transparent).clickable(onClick = onActivate)) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(it.label, color = Color.White, fontSize = 18.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Light, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val valueColor = if (selected) Color.White else Pal.Accent
            when (it) {
                is SChoice -> {
                    Text("◀", color = valueColor, fontSize = 18.sp, modifier = Modifier.clickable { onSelect(); onStep(-1) }.padding(horizontal = 12.dp, vertical = 8.dp))
                    Text(it.value(), color = valueColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("▶", color = valueColor, fontSize = 18.sp, modifier = Modifier.clickable { onSelect(); onStep(+1) }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
                is SText -> Text(it.value(), color = valueColor, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 280.dp))
                is SInfo -> Text(it.value(), color = if (selected) Color.White else Pal.Muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 300.dp))
                else -> {}
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x14FFFFFF)))
    }
}
