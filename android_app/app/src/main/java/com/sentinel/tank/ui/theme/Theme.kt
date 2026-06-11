package com.sentinel.tank.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SentinelColorScheme = darkColorScheme(
    primary = NeonGreen,
    secondary = NeonGreenDim,
    background = PureBlack,
    surface = DarkGreySurface,
    onPrimary = PureBlack,
    onSecondary = TextLight,
    onBackground = TextLight,
    onSurface = TextLight,
    error = NeonRed
)

@Composable
fun SentinelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SentinelColorScheme,
        content = content
    )
}
