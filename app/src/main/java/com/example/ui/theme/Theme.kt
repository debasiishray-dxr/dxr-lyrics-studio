package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ColorBorderSubtle = androidx.compose.ui.graphics.Color(0xFF23232D)

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioCrimson,
    onPrimary = StudioInkPrimary,
    primaryContainer = StudioCrimsonContainer,
    onPrimaryContainer = StudioInkPrimary,
    secondary = StudioChampagne,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioChampagneContainer,
    onSecondaryContainer = StudioChampagne,
    tertiary = StudioSuccess,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = StudioInkPrimary,
    surface = StudioCarbon,
    onSurface = StudioInkPrimary,
    surfaceVariant = StudioPanel,
    onSurfaceVariant = StudioInkSecondary,
    surfaceContainerLow = StudioCarbon,
    surfaceContainer = StudioPanel,
    surfaceContainerHigh = StudioPanelElevated,
    outline = StudioBorder,
    outlineVariant = ColorBorderSubtle,
    error = StudioError,
    onError = StudioInkPrimary
)

@Composable
fun DXRLyricStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = StudioTypography,
        content = content
    )
}
