package com.hadiaman.callsum.ui.util

import androidx.compose.ui.text.style.TextDirection

/**
 * Paragraph direction from the script that dominates the text, rather than its first letter.
 * Code-switched speech like "وعليكم السلام. I want to book a service" is mostly English, so it should
 * read left-to-right; a line that is mostly Arabic or Urdu reads right-to-left.
 */
fun dominantTextDirection(text: String): TextDirection {
    var rtl = 0
    var ltr = 0
    for (ch in text) {
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> rtl++
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> ltr++
        }
    }
    return if (rtl > ltr) TextDirection.Rtl else TextDirection.Ltr
}
