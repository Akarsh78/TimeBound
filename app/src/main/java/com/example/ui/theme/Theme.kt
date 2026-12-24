package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val TimeboundLightColorScheme = lightColorScheme(
    primary = TimeboundNavy,
    onPrimary = Color.White,
    primaryContainer = TimeboundSkyBanner,
    onPrimaryContainer = TimeboundBlueDeep,
    secondary = TimeboundBlue,
    onSecondary = Color.White,
    secondaryContainer = TimeboundSkyPill,
    onSecondaryContainer = TimeboundBlueDeep,
    tertiary = TimeboundGreen,
    onTertiary = Color.White,
    background = TimeboundCanvas,
    onBackground = TimeboundTextPrimary,
    surface = TimeboundWhite,
    onSurface = TimeboundTextPrimary,
    surfaceVariant = TimeboundCanvas,
    onSurfaceVariant = TimeboundTextSecondary,
    outline = TimeboundBorder,
    outlineVariant = TimeboundDashedLine,
    error = TimeboundRed,
    onError = Color.White,
    errorContainer = TimeboundRedBg,
    onErrorContainer = TimeboundRed
)

val TimeboundShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TimeboundTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = true
        }
    }

    MaterialTheme(
        colorScheme = TimeboundLightColorScheme,
        typography = TimeboundTypography,
        shapes = TimeboundShapes,
        content = content
    )
}
