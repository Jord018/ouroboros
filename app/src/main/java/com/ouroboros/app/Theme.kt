package com.ouroboros.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF2E6B30),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFCDEBC4),
    onSecondaryContainer = Color(0xFF0C2008),
    background = Color(0xFFF7FBF2),
    surface = Color(0xFFF7FBF2),
    surfaceContainerHighest = Color(0xFFE6EFDF),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9CD68F),
    onPrimary = Color(0xFF00390A),
    secondaryContainer = Color(0xFF2F4A2A),
    onSecondaryContainer = Color(0xFFCDEBC4),
    background = Color(0xFF11140F),
    surface = Color(0xFF11140F),
    surfaceContainerHighest = Color(0xFF262B23),
)

/** Green to match the snake, instead of Material's default purple. */
@Composable
fun OuroborosTheme(content: @Composable () -> Unit) =
    MaterialTheme(if (isSystemInDarkTheme()) Dark else Light, content = content)
