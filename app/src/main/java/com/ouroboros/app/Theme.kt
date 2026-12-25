package com.ouroboros.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Near-black for text and controls, also on the pastel hero whatever the level. */
val Ink = Color(0xFF101012)

private val Light = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    secondaryContainer = Ink,
    onSecondaryContainer = Color.White,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF65676B),
    surfaceContainerHighest = Color(0xFFF4F4F6),
    surfaceContainer = Color.White,
    outline = Color(0xFF8A8D91),
    outlineVariant = Color(0xFFDBDBDB),
    error = Color(0xFFC62828),
)

/** Indexed by doom level 0..4. */
val LevelBackground = listOf(
    Color(0xFFF3EEFF), Color(0xFFE9F6FF), Color(0xFFFFF6E0), Color(0xFFFFEDE6), Color(0xFFEFEFF2),
)
val LevelFill = listOf(
    Color(0xFFDCCBFF), Color(0xFFBFE3FF), Color(0xFFFFE0A3), Color(0xFFFFC9B5), Color(0xFFD3D3DA),
)

/** Light only: white with near-black, pastel colours come from the doom level. */
@Composable
fun OuroborosTheme(content: @Composable () -> Unit) = MaterialTheme(Light, content = content)
