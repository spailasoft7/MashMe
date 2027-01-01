package com.spaila.mashme.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MashmeDarkColorScheme = darkColorScheme(
    primary = RoyalBlue,
    onPrimary = TextPrimary,
    primaryContainer = RoyalBlueContainer,
    onPrimaryContainer = TextPrimary,
    secondary = RoyalBlueSoft,
    onSecondary = TextPrimary,
    background = NavyDeep,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavyCard,
    onSurfaceVariant = TextSecondary,
    outline = NavyBorder,
    error = RoseAlert,
    onError = TextPrimary
)

@Composable
fun MashmeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MashmeDarkColorScheme,
        typography = MashmeTypography,
        content = content
    )
}
