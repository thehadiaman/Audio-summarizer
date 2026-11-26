package com.hadiaman.callsum.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection

private val Base = Typography()

/**
 * Material 3 defaults with heavier headings, and text direction taken from the content itself:
 * an Arabic or Urdu line lays out right-to-left even inside the English UI.
 */
val CallSumTypography: Typography = Base.copy(
    displayLarge = Base.displayLarge.bidi(),
    displayMedium = Base.displayMedium.bidi(),
    displaySmall = Base.displaySmall.bidi(),
    headlineLarge = Base.headlineLarge.bidi(),
    headlineMedium = Base.headlineMedium.bidi(),
    headlineSmall = Base.headlineSmall.bidi().copy(fontWeight = FontWeight.SemiBold),
    titleLarge = Base.titleLarge.bidi().copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.bidi().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.bidi(),
    bodyLarge = Base.bodyLarge.bidi(),
    bodyMedium = Base.bodyMedium.bidi(),
    bodySmall = Base.bodySmall.bidi(),
    labelLarge = Base.labelLarge.bidi(),
    labelMedium = Base.labelMedium.bidi(),
    labelSmall = Base.labelSmall.bidi(),
)

private fun TextStyle.bidi() = copy(textDirection = TextDirection.Content)
