package com.ruyi.album2.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val RuyiRed = Color(0xFFC8161D)
val RuyiRedDark = Color(0xFF9E1015)
val KeepGreen = Color(0xFF2FC4A0)
val DeleteRed = Color(0xFFFF3B30)
val Gold = Color(0xFFF6CC45)

private val Light = lightColorScheme(
    primary = RuyiRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5E6),
    onPrimaryContainer = RuyiRedDark,
    secondary = KeepGreen,
    background = Color(0xFFF5F5F7),
    onBackground = Color(0xFF1C1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFEFEFF2),
    onSurfaceVariant = Color(0xFF6E6E73),
    error = DeleteRed,
    outline = Color(0xFFD8D8DC)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF6B6F),
    onPrimary = Color(0xFF3A0000),
    primaryContainer = Color(0xFF5A1013),
    onPrimaryContainer = Color(0xFFFFD5D6),
    secondary = KeepGreen,
    background = Color(0xFF111113),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    error = Color(0xFFFF453A),
    outline = Color(0xFF3A3A3C)
)

@Composable
fun RuyiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content
    )
}
