package com.atvplayer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Palette « app DVB pro » : fond nuit, verre sombre, accent cyan → indigo. */
object Pal {
    val Bg = Color(0xFF000000)
    val Surface = Color(0xFF0E0E0E)
    val SurfaceHi = Color(0xFF1C1C1C)
    val Accent = Color(0xFF1E88C7)       // bleu MetrixHD : sélection, barres, heures
    val Accent2 = Color(0xFF176FA3)
    val Amber = Color(0xFFF2C500)        // $ doré, favoris
    val Live = Color(0xFFE5301F)
    val Text = Color(0xFFFFFFFF)
    val Muted = Color(0xFFAAB0B8)
    val Panel = Color(0xC7000000)        // noir translucide (2 couches comme Metrix)
    val PanelDark = Color(0xE0000000)
    val Glass = Color(0xE0000000)
    val Bar = Color(0xC7000000)
    val Divider = Color(0x1AFFFFFF)
    val AccentBrush = Brush.horizontalGradient(listOf(Accent, Accent2))
    val TileBrush = Brush.linearGradient(listOf(Color(0xFF2A2A2A), Color(0xFF1A1A1A)))
}

@Composable
fun AtvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.Accent, background = Pal.Bg, surface = Pal.Surface,
            onSurface = Pal.Text, onBackground = Pal.Text,
        ),
        content = content,
    )
}
