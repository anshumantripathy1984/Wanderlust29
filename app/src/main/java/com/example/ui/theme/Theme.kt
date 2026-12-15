package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RoyalDarkColorScheme = darkColorScheme(
    primary = AntiqueGold,
    onPrimary = EmeraldDeep,
    primaryContainer = GoldContainer,
    onPrimaryContainer = BrightGold,
    secondary = EmeraldHighlight,
    onSecondary = TextOnDark,
    secondaryContainer = EmeraldSurface,
    onSecondaryContainer = TextOnDark,
    tertiary = TeamBRuby,
    onTertiary = Color.White,
    tertiaryContainer = CrimsonContainer,
    onTertiaryContainer = Color(0xFFFFDAD6),
    background = EmeraldDeep,
    onBackground = TextOnDark,
    surface = EmeraldTable,
    onSurface = TextOnDark,
    surfaceVariant = EmeraldCardSurface,
    onSurfaceVariant = TextMutedOnDark,
    outline = Color(0xFF2D6A54),
    error = CrimsonAccent,
    onError = Color.White
)

private val RoyalLightColorScheme = lightColorScheme(
    primary = EmeraldTable,
    onPrimary = IvoryCard,
    primaryContainer = Color(0xFFCDE9DC),
    onPrimaryContainer = EmeraldDeep,
    secondary = GoldDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E6B2),
    onSecondaryContainer = Color(0xFF2C2100),
    tertiary = CrimsonSuit,
    onTertiary = Color.White,
    background = CreamBackground,
    onBackground = TextOnLight,
    surface = IvoryCard,
    onSurface = TextOnLight,
    surfaceVariant = IvoryWarm,
    onSurfaceVariant = TextMutedOnLight,
    outline = SlateBorder,
    error = CrimsonSuit,
    onError = Color.White
)

val Royal29Shapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun Royal29Theme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RoyalDarkColorScheme else RoyalLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Royal29Typography,
        shapes = Royal29Shapes,
        content = content
    )
}
