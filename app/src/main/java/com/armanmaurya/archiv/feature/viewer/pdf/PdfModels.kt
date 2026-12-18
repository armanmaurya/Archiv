package com.armanmaurya.archiv.feature.viewer.pdf

import kotlin.math.max
import kotlin.math.min

data class TextBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

data class TextSelection(
    val basePageIndex: Int,
    val baseIndex: Int,
    val extentPageIndex: Int,
    val extentIndex: Int
) {
    val isReversed: Boolean
        get() = basePageIndex > extentPageIndex || (basePageIndex == extentPageIndex && baseIndex > extentIndex)

    val startPageIndex: Int get() = if (isReversed) extentPageIndex else basePageIndex
    val startIndex: Int get() = if (isReversed) extentIndex else baseIndex
    val endPageIndex: Int get() = if (isReversed) basePageIndex else extentPageIndex
    val endIndex: Int get() = if (isReversed) baseIndex else extentIndex
}

enum class DragHandle { LEFT, RIGHT, NONE }

data class PageText(val characters: List<TextCharacter>)
data class TextCharacter(val text: String, val boundingBox: TextBounds)
data class PageLinks(val links: List<PdfLink>)
data class PdfLink(val uri: String, val boundingBox: TextBounds)

data class SearchResult(
    val pageIndex: Int,
    val startIndex: Int,
    val endIndex: Int
)

/**
 * Groups consecutive PDF [TextCharacter]s into visual lines based on vertical bounding-box overlap.
 */
fun groupCharactersIntoLines(characters: List<TextCharacter>): List<List<TextCharacter>> {
    val lines = mutableListOf<MutableList<TextCharacter>>()
    for (char in characters) {
        val rect = char.boundingBox
        val matchingLine = lines.find { line ->
            val lineRect = line.first().boundingBox
            val overlap = min(rect.bottom, lineRect.bottom) - max(rect.top, lineRect.top)
            overlap > (rect.height * 0.5f)
        }
        if (matchingLine != null) {
            matchingLine.add(char)
        } else {
            lines.add(mutableListOf(char))
        }
    }
    return lines
}
