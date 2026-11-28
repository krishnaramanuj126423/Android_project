package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val QuizAiLightColorScheme = lightColorScheme(
    primary = IndigoDeep,
    onPrimary = Color.White,
    primaryContainer = VioletSoft,
    onPrimaryContainer = IndigoDeep,
    secondary = ElectricViolet,
    onSecondary = Color.White,
    secondaryContainer = CyanSoft,
    onSecondaryContainer = IndigoDeep,
    tertiary = CyanSpark,
    onTertiary = Color.White,
    background = CanvasBg,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = TextSecondary,
    outline = BorderHairline,
    error = CrimsonDanger,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonDanger
)

private val QuizAiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QuizAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = QuizAiLightColorScheme,
        typography = QuizAiTypography,
        shapes = QuizAiShapes,
        content = content
    )
}
