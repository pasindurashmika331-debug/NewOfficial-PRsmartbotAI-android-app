package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class PrSmartbotExtras(
    val isDark: Boolean,
    val border: Color,
    val borderSubtle: Color,
    val textMuted: Color,
    val codeBg: Color,
    val codeHeader: Color,
    val codeText: Color,
    val codeKeyword: Color,
    val codeString: Color,
    val codeComment: Color,
    val codeNumber: Color,
    val codeType: Color
)

private val DarkExtras = PrSmartbotExtras(
    isDark = true,
    border = NavyBorder,
    borderSubtle = NavyBorderSubtle,
    textMuted = DarkTextMuted,
    codeBg = CodeBgDark,
    codeHeader = CodeHeaderDark,
    codeText = CodeTextDark,
    codeKeyword = CodeKeywordDark,
    codeString = CodeStringDark,
    codeComment = CodeCommentDark,
    codeNumber = CodeNumberDark,
    codeType = CodeTypeDark
)

private val LightExtras = PrSmartbotExtras(
    isDark = false,
    border = LightBorder,
    borderSubtle = LightBorderSubtle,
    textMuted = LightTextMuted,
    codeBg = CodeBgLight,
    codeHeader = CodeHeaderLight,
    codeText = CodeTextLight,
    codeKeyword = CodeKeywordLight,
    codeString = CodeStringLight,
    codeComment = CodeCommentLight,
    codeNumber = CodeNumberLight,
    codeType = CodeTypeLight
)

val LocalPrExtras = staticCompositionLocalOf { DarkExtras }

private val DarkColorScheme = darkColorScheme(
    primary = CyanPrimaryDark,
    onPrimary = CyanOnPrimaryDark,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = CyanOnContainerDark,
    secondary = TealSecondaryDark,
    onSecondary = CyanOnPrimaryDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = CyanOnContainerDark,
    background = NavyBg,
    onBackground = DarkTextPrimary,
    surface = NavySurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = NavyBg,
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceVariant,
    surfaceContainerHighest = NavySurfaceHigh,
    outline = NavyBorder,
    outlineVariant = NavyBorderSubtle,
    error = DarkError,
    onError = Color(0xFF2E0B0B),
    errorContainer = DarkErrorContainer,
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = CyanOnPrimaryLight,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = CyanOnContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = CyanOnContainerLight,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHigh,
    outline = LightBorder,
    outlineVariant = LightBorderSubtle,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PRSmartbotTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extras = if (darkTheme) DarkExtras else LightExtras

    CompositionLocalProvider(LocalPrExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
