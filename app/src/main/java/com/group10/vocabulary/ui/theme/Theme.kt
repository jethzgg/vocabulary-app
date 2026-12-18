package com.group10.vocabulary.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object BrutalPalette {
    val MintCanvas = Color(0xFFC3F7E4)
    val Ink = Color(0xFF111111)
    val InkMuted = Color(0xFF3A4742)
    val White = Color(0xFFFFFFFF)

    val Cream = Color(0xFFFFF1C1)
    val Blush = Color(0xFFFDE6F0)
    val Sky = Color(0xFFDCEBFF)
    val MintCard = Color(0xFFD6FAEC)

    val Orange = Color(0xFFFF6B35)
    val Indigo = Color(0xFF5A4FF3)
    val Charcoal = Color(0xFF1C1C1E)
    val Danger = Color(0xFFD93025)
    val DangerContainer = Color(0xFFFFDAD6)
    val SuccessContainer = Color(0xFFC8F7DC)

    val DisabledContainer = Color(0xFFE6EEEB)
    val DisabledContent = Color(0xFF778580)

    fun pastelForIndex(index: Int): Color = when (Math.floorMod(index, 4)) {
        0 -> Cream
        1 -> Blush
        2 -> Sky
        else -> MintCard
    }
}

private val BrutalColorScheme = lightColorScheme(
    primary = BrutalPalette.Orange,
    onPrimary = BrutalPalette.Ink,
    primaryContainer = BrutalPalette.SuccessContainer,
    onPrimaryContainer = BrutalPalette.Ink,
    secondary = BrutalPalette.Indigo,
    onSecondary = BrutalPalette.White,
    secondaryContainer = BrutalPalette.Cream,
    onSecondaryContainer = BrutalPalette.Ink,
    tertiary = BrutalPalette.Sky,
    onTertiary = BrutalPalette.Ink,
    background = BrutalPalette.MintCanvas,
    onBackground = BrutalPalette.Ink,
    surface = BrutalPalette.MintCanvas,
    onSurface = BrutalPalette.Ink,
    surfaceVariant = BrutalPalette.Cream,
    onSurfaceVariant = BrutalPalette.InkMuted,
    outline = BrutalPalette.Ink,
    outlineVariant = BrutalPalette.Ink,
    error = BrutalPalette.Danger,
    onError = BrutalPalette.White,
    errorContainer = BrutalPalette.DangerContainer,
    onErrorContainer = BrutalPalette.Ink,
)

private val BrutalTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 27.sp,
        lineHeight = 33.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Bold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
    ),
)

private val BrutalShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(3.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(6.dp),
)

@Composable
fun VocabularyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrutalColorScheme,
        typography = BrutalTypography,
        shapes = BrutalShapes,
        content = content,
    )
}
