package com.unsubd.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Live palette accessors — every screen that reads these recomposes when the
// theme changes, because ThemeState.current is Compose state.
val OliveBg get() = ThemeState.current.bg
val OliveSurface get() = ThemeState.current.surface
val OliveSurface2 get() = ThemeState.current.surface2
val Bone get() = ThemeState.current.accent
val TextWarm get() = ThemeState.current.text
val Subtle get() = ThemeState.current.subtle
val Faint get() = ThemeState.current.faint

@Composable
fun UNSUBDTheme(content: @Composable () -> Unit) {
    // The app is dark-only by design; colors follow the picked theme.
    val p = ThemeState.current
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = p.accent,
            onPrimary = p.bg,
            primaryContainer = p.surface,
            onPrimaryContainer = p.accent,
            secondary = p.surface2,
            onSecondary = p.text,
            background = p.bg,
            onBackground = p.text,
            surface = p.bg,
            onSurface = p.text,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.subtle,
            outline = p.faint,
        ),
        content = content,
    )
}
