package com.armanmaurya.archiv.feature.viewer.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSelectionTest {

    @Test
    fun `forward selection preserves base and extent order`() {
        val sel = TextSelection(basePageIndex = 0, baseIndex = 2, extentPageIndex = 1, extentIndex = 5)

        assertFalse(sel.isReversed)
        assertEquals(0, sel.startPageIndex)
        assertEquals(2, sel.startIndex)
        assertEquals(1, sel.endPageIndex)
        assertEquals(5, sel.endIndex)
    }

    @Test
    fun `reversed selection swaps start and end across pages and same page`() {
        val crossPage = TextSelection(basePageIndex = 2, baseIndex = 1, extentPageIndex = 0, extentIndex = 9)
        assertTrue(crossPage.isReversed)
        assertEquals(0, crossPage.startPageIndex)
        assertEquals(9, crossPage.startIndex)
        assertEquals(2, crossPage.endPageIndex)
        assertEquals(1, crossPage.endIndex)

        val samePage = TextSelection(basePageIndex = 1, baseIndex = 10, extentPageIndex = 1, extentIndex = 3)
        assertTrue(samePage.isReversed)
        assertEquals(3, samePage.startIndex)
        assertEquals(10, samePage.endIndex)
    }

    @Test
    fun `groupCharactersIntoLines groups overlapping baselines and splits distinct lines`() {
        val chars = listOf(
            TextCharacter("A", TextBounds(0f, 10f, 10f, 20f)),
            TextCharacter("B", TextBounds(12f, 10f, 22f, 20f)),
            TextCharacter("C", TextBounds(0f, 30f, 10f, 40f))
        )

        val lines = groupCharactersIntoLines(chars)
        assertEquals(2, lines.size)
        assertEquals(listOf("A", "B"), lines[0].map { it.text })
        assertEquals(listOf("C"), lines[1].map { it.text })
    }
}
