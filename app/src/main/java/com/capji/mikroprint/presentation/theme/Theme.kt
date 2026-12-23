package com.capji.mikroprint.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

val Slate = Color(0xFF0F172A)
val SlateCard = Color(0xFF1E293B)
val SlateLine = Color(0xFF334155)
val Cyan = Color(0xFF06B6D4)
val Emerald = Color(0xFF10B981)
val Rose = Color(0xFFF43F5E)
val TextMain = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)

private val Colors = darkColorScheme(
    primary = Cyan,
    onPrimary = Slate,
    secondary = Emerald,
    onSecondary = Slate,
    background = Slate,
    onBackground = TextMain,
    surface = Slate,
    onSurface = TextMain,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextMuted,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCard,
    outline = SlateLine,
    error = Rose,
)

@Composable
fun MikroPrintTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = Colors, content = content)
    }
}
