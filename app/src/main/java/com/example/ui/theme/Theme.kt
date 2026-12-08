package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val BlockoliLightColorScheme = lightColorScheme(
    primary = BlockoliGreen,
    onPrimary = PureWhite,
    primaryContainer = BlockoliMintChipBg,
    onPrimaryContainer = BlockoliDarkGreen,
    secondary = BlockoliOrange,
    onSecondary = PureWhite,
    secondaryContainer = BlockoliLimeCard,
    onSecondaryContainer = BlockoliDarkGreen,
    tertiary = BlockoliTealHeader,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SidebarIceBg,
    onSurfaceVariant = TextSecondary,
    outline = BorderLight,
)

@Composable
fun BlockoliTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = BlockoliLightColorScheme,
        typography = BlockoliTypography,
        content = content,
    )
}
