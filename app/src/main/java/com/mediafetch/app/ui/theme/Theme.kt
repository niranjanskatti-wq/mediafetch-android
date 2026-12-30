package com.mediafetch.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MediaFetchDarkColorScheme = darkColorScheme(
    primary = CyanAccent,
    onPrimary = BackgroundDark,
    primaryContainer = IndigoAccent.copy(alpha = 0.22f),
    onPrimaryContainer = CyanBright,
    secondary = IndigoAccent,
    onSecondary = TextPrimary,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = TextPrimary,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceBorder,
    outlineVariant = SurfaceBorder.copy(alpha = 0.6f),
    error = ErrorRed,
    onError = TextPrimary
)

@Composable
fun MediaFetchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MediaFetchDarkColorScheme,
        typography = MediaFetchTypography,
        content = content
    )
}
