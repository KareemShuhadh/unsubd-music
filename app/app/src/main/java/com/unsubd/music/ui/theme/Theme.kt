package com.unsubd.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// UNSUBD palette — olive #4F5330 + bone #EEE7D7 (matches the design mockups)
val OliveBg = Color(0xFF11120A)        // near-black olive
val OliveSurface = Color(0xFF4F5330)   // #4F5330
val OliveSurface2 = Color(0xFF6C7048)  // lighter olive
val Bone = Color(0xFFEEE7D7)           // #EEE7D7
val TextWarm = Color(0xFFFAF9F2)
val Subtle = Color(0xFFCBCCB8)
val Faint = Color(0xFF92947A)

private val UnsubdColors = darkColorScheme(
    primary = Bone,
    onPrimary = OliveBg,
    primaryContainer = OliveSurface,
    onPrimaryContainer = Bone,
    secondary = OliveSurface2,
    onSecondary = TextWarm,
    background = OliveBg,
    onBackground = TextWarm,
    surface = OliveBg,
    onSurface = TextWarm,
    surfaceVariant = OliveSurface,
    onSurfaceVariant = Subtle,
    outline = Faint,
)

@Composable
fun UNSUBDTheme(content: @Composable () -> Unit) {
    // The app is dark-only by design
    MaterialTheme(
        colorScheme = UnsubdColors,
        content = content,
    )
}
