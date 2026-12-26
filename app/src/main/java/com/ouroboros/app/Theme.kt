package com.ouroboros.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Dark plum for text and dark controls. */
val Ink = Color(0xFF25123F)
val Cream = Color(0xFFFFF4DE)
val Sheet = Color(0xFFFFFBF3)
val Sand = Color(0xFFF3EADB)
val Muted = Color(0xFF6B5D7E)
val Edge = Color(0xFFEFE6D8)
val Pink = Color(0xFFD81E6B)
val PinkDeep = Color(0xFFA01350)
val Sunny = Color(0xFFFFC83D)

/** The colours of the snake's skin, from the top left to the bottom right. */
val Rainbow = Brush.linearGradient(listOf(Sunny, Color(0xFFF35266), Color(0xFFAB2DB7), Color(0xFF5049DE)))

/** Rounded heading font with Thai letters (SIL Open Font License, see assets/licenses). */
val Mitr = FontFamily(Font(R.font.mitr_medium, FontWeight.Medium), Font(R.font.mitr_semibold, FontWeight.SemiBold))

private val Light = lightColorScheme(
    primary = Ink,
    onPrimary = Cream,
    secondaryContainer = Ink,
    onSecondaryContainer = Cream,
    background = Sheet,
    onBackground = Ink,
    surface = Sheet,
    onSurface = Ink,
    onSurfaceVariant = Muted,
    surfaceContainerHighest = Sand,
    surfaceContainerHigh = Color.White,
    surfaceContainer = Sheet,
    outline = Color(0xFF8A7F99),
    outlineVariant = Edge,
    error = Color(0xFFB3152E),
)

private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = Mitr, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = Mitr, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Mitr, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = Mitr, fontWeight = FontWeight.Medium),
        titleSmall = titleSmall.copy(fontFamily = Mitr, fontWeight = FontWeight.Medium),
    )
}

/** Light only. */
@Composable
fun OuroborosTheme(content: @Composable () -> Unit) = MaterialTheme(Light, typography = Type, content = content)
