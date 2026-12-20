package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ChispaLightColorScheme = lightColorScheme(
    primary = SparkOrange,
    onPrimary = ChispaWhite,
    primaryContainer = SparkOrangeSoft,
    onPrimaryContainer = SparkOrangeDark,
    secondary = SparkAmber,
    onSecondary = InkPrimary,
    secondaryContainer = SparkAmberSoft,
    onSecondaryContainer = InkPrimary,
    background = ChispaCream,
    onBackground = InkPrimary,
    surface = ChispaWhite,
    onSurface = InkPrimary,
    surfaceVariant = ChispaCreamDeep,
    onSurfaceVariant = InkSecondary,
    outline = ChispaBorderStrong,
    outlineVariant = ChispaBorder,
    error = ErrorRed,
    onError = ChispaWhite,
    errorContainer = ErrorRedSoft,
    onErrorContainer = ErrorRed,
)

private val ChispaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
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
