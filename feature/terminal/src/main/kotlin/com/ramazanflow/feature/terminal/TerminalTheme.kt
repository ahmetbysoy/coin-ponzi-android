package com.ramazanflow.feature.terminal

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TerminalBackground = Color(0xFF080B12)
val TerminalPanel = Color(0xFF0E131E)
val TerminalLine = Color(0xFF202838)
val TerminalText = Color(0xFFF3F5FA)
val TerminalMuted = Color(0xFF7B8498)
val TerminalViolet = Color(0xFF9F8CFF)
val TerminalBuy = Color(0xFF70DDC2)
val TerminalSell = Color(0xFFEF87AC)

private val scheme = darkColorScheme(
    primary = TerminalViolet,
    secondary = TerminalBuy,
    tertiary = TerminalSell,
    background = TerminalBackground,
    surface = TerminalPanel,
    onBackground = TerminalText,
    onSurface = TerminalText,
    outline = TerminalLine,
)

@Composable
fun RamazanFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
