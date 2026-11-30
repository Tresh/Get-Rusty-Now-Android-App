package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class BrutalPalette(
    val border: Color,
    val shadow: Color,
    val highlight: Color,
    val sand: Color,
    val success: Color,
    val successContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val isDark: Boolean,
)

val LocalBrutalPalette = staticCompositionLocalOf {
    BrutalPalette(
        border = HairlineLight,
        shadow = Color.Transparent,
        highlight = HighlightYellow,
        sand = SandSurface,
        success = SuccessGreen,
        successContainer = SuccessContainerLight,
        error = ErrorRed,
        errorContainer = ErrorContainerLight,
        isDark = false,
    )
}

private val LightColors = lightColorScheme(
    primary = RustOrange,
    onPrimary = Color.White,
    primaryContainer = HighlightYellow,
    onPrimaryContainer = InkBlack,
    secondary = SandSurface,
    onSecondary = InkBlack,
    secondaryContainer = SandSurface,
    onSecondaryContainer = InkBlack,
    tertiary = HighlightYellow,
    onTertiary = InkBlack,
    background = WarmPaper,
    onBackground = InkBlack,
    surface = PureCard,
    onSurface = InkBlack,
    surfaceVariant = SandSurface,
    onSurfaceVariant = MutedInk,
    outline = HairlineLight,
    error = ErrorRed,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = DarkRustOrange,
    onPrimary = Color(0xFF191410),
    primaryContainer = DarkHighlightYellow,
    onPrimaryContainer = DarkPaperText,
    secondary = DarkSurfaceElevated,
    onSecondary = DarkPaperText,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkPaperText,
    tertiary = DarkHighlightYellow,
    onTertiary = DarkPaperText,
    background = DarkBackground,
    onBackground = DarkPaperText,
    surface = DarkSurface,
    onSurface = DarkPaperText,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMutedText,
    outline = HairlineDark,
    error = DarkErrorRed,
    onError = Color(0xFF191410),
)

private val MinimalShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GetRustyTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) {
        BrutalPalette(
            border = HairlineDark,
            shadow = Color.Transparent,
            highlight = DarkHighlightYellow,
            sand = DarkSurfaceElevated,
            success = DarkSuccessGreen,
            successContainer = DarkSuccessContainer,
            error = DarkErrorRed,
            errorContainer = DarkErrorContainer,
            isDark = true,
        )
    } else {
        BrutalPalette(
            border = HairlineLight,
            shadow = Color.Transparent,
            highlight = HighlightYellow,
            sand = SandSurface,
            success = SuccessGreen,
            successContainer = SuccessContainerLight,
            error = ErrorRed,
            errorContainer = ErrorContainerLight,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalBrutalPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = GetRustyTypography,
            shapes = MinimalShapes,
            content = content,
        )
    }
}
