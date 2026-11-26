package com.hadiaman.callsum.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Teal40,
    onPrimary = Color.White,
    primaryContainer = Teal90,
    onPrimaryContainer = Teal10,
    inversePrimary = Teal80,
    secondary = Sage40,
    onSecondary = Color.White,
    secondaryContainer = Sage90,
    onSecondaryContainer = Sage20,
    tertiary = Navy40,
    onTertiary = Color.White,
    tertiaryContainer = Navy90,
    onTertiaryContainer = Navy20,
    background = N98,
    onBackground = N10,
    surface = N98,
    onSurface = N10,
    surfaceVariant = NV90,
    onSurfaceVariant = NV30,
    surfaceTint = Teal40,
    inverseSurface = N20,
    inverseOnSurface = N95,
    outline = NV50,
    outlineVariant = NV80,
    surfaceBright = N98,
    surfaceDim = N87,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = N96,
    surfaceContainer = N94,
    surfaceContainerHigh = N92,
    surfaceContainerHighest = N90,
)

private val DarkColors = darkColorScheme(
    primary = Teal80,
    onPrimary = Teal20,
    primaryContainer = Teal30,
    onPrimaryContainer = Teal90,
    inversePrimary = Teal40,
    secondary = Sage80,
    onSecondary = Sage20,
    secondaryContainer = Sage30,
    onSecondaryContainer = Sage90,
    tertiary = Navy80,
    onTertiary = Navy20,
    tertiaryContainer = Navy30,
    onTertiaryContainer = Navy90,
    background = N6,
    onBackground = N90,
    surface = N6,
    onSurface = N90,
    surfaceVariant = NV30,
    onSurfaceVariant = NV80,
    surfaceTint = Teal80,
    inverseSurface = N90,
    inverseOnSurface = N20,
    outline = NV60,
    outlineVariant = NV30,
    surfaceBright = N24,
    surfaceDim = N6,
    surfaceContainerLowest = N4,
    surfaceContainerLow = N10,
    surfaceContainer = N12,
    surfaceContainerHigh = N17,
    surfaceContainerHighest = N22,
)

@Composable
fun CallSumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CallSumTypography,
        content = content,
    )
}
