package com.merkost.metronome.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private const val FirstIdeographCode = 0x2E80

internal data class WholeWordAutoSize(val minSize: Int, val maxSize: Int) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var low = minSize
        var high = maxSize
        var best = minSize
        while (low <= high) {
            val size = (low + high) / 2
            val result = performLayout(constraints, text, size.sp)
            if (!result.hasVisualOverflow && !result.splitsAWord(text.text)) {
                best = size
                low = size + 1
            } else {
                high = size - 1
            }
        }
        return best.sp
    }
}

internal fun TextLayoutResult.splitsAWord(text: String): Boolean =
    (0 until lineCount - 1).any { line ->
        val end = getLineEnd(line)
        end in 1 until text.length && text[end - 1].isWordPart() && text[end].isWordPart()
    }

private fun Char.isWordPart(): Boolean = code < FirstIdeographCode && isLetterOrDigit()
