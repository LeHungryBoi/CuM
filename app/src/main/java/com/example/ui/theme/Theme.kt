package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val MultiverseDarkScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = ObsidianVoid,
    primaryContainer = CyanDeep,
    onPrimaryContainer = InkPrimary,
    secondary = AmberHorizon,
    onSecondary = ObsidianVoid,
    secondaryContainer = AmberDeep,
    onSecondaryContainer = InkPrimary,
    tertiary = VioletPrism,
    onTertiary = ObsidianVoid,
    tertiaryContainer = VioletDeep,
    onTertiaryContainer = InkPrimary,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = InkSecondary,
    outline = ObsidianOutline,
    error = SignalRed,
    onError = ObsidianVoid
)

private val CumShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun CumTheme(
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        MultiverseDarkScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CumTypography,
        shapes = CumShapes,
        content = content
    )
}
