package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val AmalDarkColorScheme = darkColorScheme(
    primary = AmalMint,
    onPrimary = AmalForest,
    primaryContainer = AmalPine,
    onPrimaryContainer = AmalWarmOffWhite,
    secondary = AmalGold,
    onSecondary = AmalForest,
    secondaryContainer = AmalPineElevated,
    onSecondaryContainer = AmalGold,
    tertiary = AmalEmerald,
    onTertiary = Color.White,
    background = AmalForest,
    onBackground = AmalTextPrimaryDark,
    surface = AmalForestDarkSurface,
    onSurface = AmalTextPrimaryDark,
    surfaceVariant = AmalPine,
    onSurfaceVariant = AmalTextSecondaryDark,
    outline = AmalOutlineDark,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = AmalErrorContainerDark,
    onErrorContainer = Color(0xFFFEE2E2),
)

val AmalLightColorScheme = lightColorScheme(
    primary = AmalEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCFCE7),
    onPrimaryContainer = AmalForest,
    secondary = AmalGold,
    onSecondary = AmalForest,
    secondaryContainer = AmalGoldSoft,
    onSecondaryContainer = AmalForest,
    tertiary = AmalPine,
    onTertiary = Color.White,
    background = AmalWarmOffWhite,
    onBackground = AmalTextPrimaryLight,
    surface = AmalCardLight,
    onSurface = AmalTextPrimaryLight,
    surfaceVariant = AmalSurfaceVariantLight,
    onSurfaceVariant = AmalTextSecondaryLight,
    outline = AmalOutlineLight,
    error = AmalErrorRed,
    onError = Color.White,
    errorContainer = AmalErrorContainerLight,
    onErrorContainer = Color(0xFF7F1D1D),
)

val AmalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AmalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AmalDarkColorScheme else AmalLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AmalTypography,
        shapes = AmalShapes,
        content = content,
    )
}
