package com.example.skupsie.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DD5AF), onPrimary = Color(0xFF103723),
    primaryContainer = Color(0xFF27543A), onPrimaryContainer = Color(0xFFD7F3DD),
    secondary = Color(0xFFB1CDB7), onSecondary = Color(0xFF1C3625),
    secondaryContainer = Color(0xFF2C4434), onSecondaryContainer = Color(0xFFD5EBD9),
    background = Color(0xFF111A16), onBackground = Color(0xFFE3EBE4),
    surface = Color(0xFF1C2821), onSurface = Color(0xFFE3EBE4),
    surfaceVariant = Color(0xFF2B3930), onSurfaceVariant = Color(0xFFBAC9BD),
    surfaceContainer = Color(0xFF1F2D24), surfaceContainerHigh = Color(0xFF29382F),
    surfaceContainerHighest = Color(0xFF34443A),
    outline = Color(0xFF8A9D8E), outlineVariant = Color(0xFF485C4D),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF6F2925), onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF205C3B), onPrimary = Color.White,
    primaryContainer = Color(0xFFD7EBCF), onPrimaryContainer = Color(0xFF143722),
    secondary = Color(0xFF4F6854), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EEDB), onSecondaryContainer = Color(0xFF243B2A),
    background = Color(0xFFFAF7F0), onBackground = Color(0xFF1B2920),
    surface = Color(0xFFFFFCF5), onSurface = Color(0xFF1B2920),
    surfaceVariant = Color(0xFFE5EADF), onSurfaceVariant = Color(0xFF47574B),
    surfaceContainer = Color(0xFFF1F0E7), surfaceContainerHigh = Color(0xFFEAECE2),
    surfaceContainerHighest = Color(0xFFE2E6DC),
    outline = Color(0xFF738474), outlineVariant = Color(0xFFC5CEC1),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002)
)

@Composable
fun SkupSieTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
