package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ChispaLightColorScheme = lightColorScheme(
    primary = ChispaSpark,
    onPrimary = ChispaSurface,
    primaryContainer = ChispaSparkSoft,
    onPrimaryContainer = ChispaSparkDark,
    secondary = ChispaAmber,
    onSecondary = ChispaInk,
    secondaryContainer = ChispaAmberSoft,
    onSecondaryContainer = ChispaAmberText,
    tertiary = ChispaInfo,
    onTertiary = ChispaSurface,
    tertiaryContainer = ChispaInfoSoft,
    onTertiaryContainer = ChispaInfo,
    background = ChispaCream,
    onBackground = ChispaInk,
    surface = ChispaSurface,
    onSurface = ChispaInk,
    surfaceVariant = ChispaCreamDeep,
    onSurfaceVariant = ChispaInkSecondary,
    outline = ChispaBorderStrong,
    outlineVariant = ChispaBorder,
    error = ChispaDanger,
    onError = ChispaSurface,
    errorContainer = ChispaDangerSoft,
    onErrorContainer = ChispaDangerDark,
)

val ChispaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ChispaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChispaLightColorScheme,
        typography = ChispaTypography,
        shapes = ChispaShapes,
        content = content,
    )
}
