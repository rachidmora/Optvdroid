package com.atvplayer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Palette « app DVB pro » : fond nuit, verre sombre, accent cyan → indigo. */
object Pal {
    val Bg = Color(0xFF101318)
    val Surface = Color(0xFF181C25)
    val SurfaceHi = Color(0xFF232836)
    val Accent = Color(0xFF3F8CFF)       // bleu des émissions, barres de progression
    val Accent2 = Color(0xFF2F6FE0)
    val Amber = Color(0xFFE8B94A)        // $ doré (chaîne cryptée lue), favoris
    val Live = Color(0xFFE04848)
    val Text = Color(0xFFF2F4F8)
    val Muted = Color(0xFF9AA3B2)
    val Panel = Color(0xE0121520)        // panneaux sombres translucides
    val PanelDark = Color(0xF0101318)
    val Glass = Color(0xE0121520)
    val Bar = Color(0xEB181C25)
    val Divider = Color(0x14FFFFFF)
    val AccentBrush = Brush.horizontalGradient(listOf(Accent, Accent2))
    val TileBrush = Brush.linearGradient(listOf(Color(0xFF2A2F3B), Color(0xFF1A1D26)))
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
