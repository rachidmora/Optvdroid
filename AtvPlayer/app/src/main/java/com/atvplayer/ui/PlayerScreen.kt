package com.atvplayer.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.atvplayer.MainViewModel
import com.atvplayer.PlayerController
import com.atvplayer.SubtitleEngine
import com.atvplayer.data.Channel
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout

enum class Panel { None, Audio, Subs, Image, Quality }

@Composable
fun PlayerScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val activity = ctx as Activity
    val controller = remember { PlayerController(ctx.applicationContext, vm.prefs) }
    val subs = remember { SubtitleEngine(ctx.applicationContext, vm.prefs) }

    // Plein écran immersif + paysage (comme une TV)
    DisposableEffect(Unit) {
        val w = activity.window
        val ic = WindowCompat.getInsetsController(w, w.decorView)
        ic.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ic.hide(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)   // l'écran ne s'éteint plus pendant la lecture
        onDispose {
            w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            ic.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            vm.prefs.saveImage(controller.image)
            controller.release()
        }
    }

    val ch = vm.current
    LaunchedEffect(ch?.ref, vm.api) { ch?.let { controller.play(vm.api.streamUrl(it)) } }
    LaunchedEffect(ch?.ref) { subs.clear() }
    // Mémorise le cryptage de la chaîne : $ doré = cryptée et lue, $ blanc = cryptée sans image, rien = en clair
    val sinfo = controller.live.info
    LaunchedEffect(ch?.ref, sinfo, controller.videoReady, controller.noSignal) {
        val c0 = ch ?: return@LaunchedEffect
        if (sinfo == null) return@LaunchedEffect
        if (sinfo.crypted) { if (controller.videoReady) vm.markEnc(c0, 'g') else if (controller.noSignal) vm.markEnc(c0, 'w') }
        else if (controller.videoReady) vm.markEnc(c0, 'c')
    }
    var panel by remember { mutableStateOf(Panel.None) }
    var showBar by remember { mutableStateOf(false) }
    var barTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(barTick, showBar) { if (showBar) { delay(5000); showBar = false } }
    LaunchedEffect(ch?.ref) { if (!vm.showList) { showBar = true; barTick++ } }

    // Messages (audio/SRT externes)
    controller.message?.let { msg ->
        LaunchedEffect(msg) {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            controller.clearMessage()
        }
    }

    fun toggle(p: Panel) { panel = if (panel == p) Panel.None else p; if (panel != Panel.None) showBar = false }

    // Touches de télécommande : couleurs, CH+/-, OK
    DisposableEffect(Unit) {
        vm.keyHandler = handler@{ code ->
            if (vm.settingsOpen) return@handler vm.settingsKeys?.invoke(code) ?: false
            if (vm.showList && panel == Panel.None) {
                when (code) {
                    KeyEvent.KEYCODE_DPAD_UP -> { vm.moveCursor(-1); return@handler true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { vm.moveCursor(+1); return@handler true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> { vm.stepBouquet(-1); return@handler true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { vm.stepBouquet(+1); return@handler true }
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> { vm.moveCursor(-9); return@handler true }
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> { vm.moveCursor(+9); return@handler true }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { vm.playCursor(); return@handler true }
                    KeyEvent.KEYCODE_PROG_RED -> { vm.toggleFavorites(); return@handler true }
                    KeyEvent.KEYCODE_PROG_GREEN -> { vm.nextIn(vm.bouquets); return@handler true }
                    KeyEvent.KEYCODE_PROG_YELLOW -> { vm.nextIn(vm.satellites); return@handler true }
                    KeyEvent.KEYCODE_PROG_BLUE -> { vm.searching = !vm.searching; if (!vm.searching) vm.query = ""; return@handler true }
                    KeyEvent.KEYCODE_MENU -> { vm.settingsOpen = true; return@handler true }
                }
            }
            when (code) {
                KeyEvent.KEYCODE_PROG_RED -> { toggle(Panel.Audio); true }
                KeyEvent.KEYCODE_PROG_GREEN -> { toggle(Panel.Subs); true }
                KeyEvent.KEYCODE_PROG_YELLOW -> { toggle(Panel.Image); true }
                KeyEvent.KEYCODE_PROG_BLUE -> { toggle(Panel.Quality); true }
                KeyEvent.KEYCODE_INFO -> { showBar = !showBar; barTick++; true }
                KeyEvent.KEYCODE_CHANNEL_UP -> { vm.zap(+1); true }
                KeyEvent.KEYCODE_CHANNEL_DOWN -> { vm.zap(-1); true }
                KeyEvent.KEYCODE_DPAD_UP -> if (!vm.showList && panel == Panel.None) { vm.zap(+1); true } else false
                KeyEvent.KEYCODE_DPAD_DOWN -> if (!vm.showList && panel == Panel.None) { vm.zap(-1); true } else false
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                    if (!vm.showList && panel == Panel.None) { vm.openList(); true } else false
                else -> false
            }
        }
        onDispose { vm.keyHandler = null }
    }

    BackHandler(enabled = panel != Panel.None || vm.showList) {
        if (panel != Panel.None) panel = Panel.None else vm.showList = false
    }

    val nowSec by produceState(System.currentTimeMillis() / 1000) {
        while (true) { delay(5_000); value = System.currentTimeMillis() / 1000 }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures {
                    when {
                        panel != Panel.None -> panel = Panel.None
                        vm.showList -> { if (vm.current != null) vm.showList = false }
                        else -> { showBar = !showBar; barTick++ }
                    }
                }
            }
            .pointerInput(Unit) {
                var accX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { accX = 0f },
                    onDragEnd = { if (!vm.showList && panel == Panel.None && accX > 120f) vm.openList() },
                ) { _, dx -> accX += dx }
            }
            .pointerInput(Unit) {
                var acc = 0f
                detectVerticalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = {
                        if (!vm.showList) { if (acc < -120f) vm.zap(+1) else if (acc > 120f) vm.zap(-1) }
                    },
                ) { _, dy -> acc += dy }
            },
    ) {
        AndroidView(
            factory = { c -> VLCVideoLayout(c).also { controller.attach(it) } },
            modifier = Modifier.fillMaxSize(),
        )

        // Comme sur un vrai récepteur : écran noir pendant le changement de chaîne (pas de cercle qui tourne),
        // puis fondu vers l'image. Si rien n'arrive : « PAS DE SIGNAL ».
        val cover by animateFloatAsState(if (controller.videoReady) 0f else 1f, tween(if (controller.videoReady) 350 else 80), label = "cover")
        if (cover > 0.01f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = cover)), contentAlignment = Alignment.Center) {
                if (controller.noSignal) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("PAS DE SIGNAL", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
                        Text(ch?.name ?: "", color = Pal.Muted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
                        Text(controller.lastEvent, color = Color(0x55FFFFFF), fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
                    }
                }
            }
        }

        // Sous-titres SRT (style OSN)
        SubtitleOverlay(subs)
        LiveSubsOverlay(controller.live, subs)

        AnimatedVisibility(
            showBar && !vm.showList && panel == Panel.None,
            Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            if (ch != null) SkinInfoBar(vm, ch, nowSec, controller, controller.live,
                onRed = { toggle(Panel.Audio) }, onGreen = { toggle(Panel.Subs) },
                onYellow = { toggle(Panel.Image) }, onBlue = { toggle(Panel.Quality) },
                onList = { vm.openList() },
            )
        }

        // Horloge en haut à droite, comme sur le récepteur
        if (showBar && !vm.showList && panel == Panel.None) {
            Text(fmtTime(nowSec), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 30.dp, top = 12.dp))
        }

        // Liste des chaînes : moitié gauche de l'écran, par-dessus la vidéo
        AnimatedVisibility(
            vm.showList,
            Modifier.align(Alignment.CenterStart),
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
        ) {
            ChannelPanel(vm, nowSec) { vm.settingsOpen = true }
        }

        // Panneaux de réglage (à droite)
        AnimatedVisibility(
            panel != Panel.None, Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            SidePanel(panel, controller, subs, vm.current?.let { vm.now[it.key]?.begin }, onClose = { panel = Panel.None })
        }

        // Réglages plein écran, comme le menu d'un récepteur
        if (vm.settingsOpen) SettingsScreen(vm, controller, if (vm.config.host.isBlank()) 3 else 0) { vm.settingsOpen = false }
    }
}
