package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    secondary = AccentGrayLight,
    onSecondary = PureWhite,
    background = PureBlack,
    onBackground = PureWhite,
    surface = DarkGray,
    onSurface = PureWhite,
    surfaceVariant = MediumGray,
    onSurfaceVariant = AccentGrayLight,
    outline = MediumGray
)

private val LightColorScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    secondary = AccentGrayDark,
    onSecondary = PureBlack,
    background = SoftGrayBackground,
    onBackground = PureBlack,
    surface = PureWhite,
    onSurface = PureBlack,
    surfaceVariant = SoftGrayBackground,
    onSurfaceVariant = AccentGrayDark,
    outline = LightGrayBorder
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // We enforce the premium monochrome design, so dynamic color extraction from the wallpaper is disabled.
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
