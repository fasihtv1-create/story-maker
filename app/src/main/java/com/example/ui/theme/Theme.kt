package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StoryLightColorScheme = lightColorScheme(
    primary = RoyalViolet,
    onPrimary = Color.White,
    primaryContainer = SoftLavender,
    onPrimaryContainer = DeepPlum,
    secondary = BlushRose,
    onSecondary = Color.White,
    secondaryContainer = PetalPink,
    onSecondaryContainer = Color(0xFF701A43),
    tertiary = ChampagneGold,
    onTertiary = Color(0xFF3E2700),
    background = LightBgTop,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = MistLavender,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0xFFD6C8F0),
    outlineVariant = Color(0xFFECE4FA),
    error = ErrorRose,
    onError = Color.White
)

private val StoryDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = ChampagneGold,
    onTertiary = Color(0xFF3E2700),
    background = DarkBgTop,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF533E7A),
    outlineVariant = Color(0xFF362457),
    error = ErrorRoseDark,
    onError = Color(0xFF4C0519)
)

@Immutable
data class StoryGlassPalette(
    val isDark: Boolean,
    val backgroundBrush: Brush,
    val accentBrush: Brush,
    val softGlowBrush: Brush,
    val glassFill: Color,
    val glassBorder: Color,
    val navBarFill: Color
)

private val LightGlassPalette = StoryGlassPalette(
    isDark = false,
    backgroundBrush = Brush.verticalGradient(
        colors = listOf(LightBgTop, LightBgMid, LightBgBottom)
    ),
    accentBrush = Brush.linearGradient(
        colors = listOf(RoyalViolet, VelvetIris, BlushRose)
    ),
    softGlowBrush = Brush.radialGradient(
        colors = listOf(Color(0x33EC4899), Color(0x1F8B5CF6), Color.Transparent)
    ),
    glassFill = LightSurfaceGlass,
    glassBorder = LightBorderGlass,
    navBarFill = Color(0xE8FFFFFF)
)

private val DarkGlassPalette = StoryGlassPalette(
    isDark = true,
    backgroundBrush = Brush.verticalGradient(
        colors = listOf(DarkBgTop, DarkBgMid, DarkBgBottom)
    ),
    accentBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF7C3AED), Color(0xFFA855F7), Color(0xFFEC4899))
    ),
    softGlowBrush = Brush.radialGradient(
        colors = listOf(Color(0x38EC4899), Color(0x286D28D9), Color.Transparent)
    ),
    glassFill = DarkSurfaceGlass,
    glassBorder = DarkBorderGlass,
    navBarFill = Color(0xEB1B102E)
)

val LocalStoryGlassPalette = staticCompositionLocalOf { LightGlassPalette }

val StoryShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Composable
fun StoryMakerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) StoryDarkColorScheme else StoryLightColorScheme
    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    CompositionLocalProvider(LocalStoryGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = StoryShapes,
            content = content
        )
    }
}
