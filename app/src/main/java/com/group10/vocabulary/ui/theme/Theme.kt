package com.group10.vocabulary.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF16594C),
    secondaryContainer = Color(0xFFCDE9E0),
    onSecondaryContainer = Color(0xFF112F29),
)
private val DarkColors = darkColorScheme(primary = Color(0xFF8BD5C2))

@Composable
fun VocabularyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
