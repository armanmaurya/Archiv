package com.armanmaurya.archiv.feature.viewer.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun `parse extracts headings, inline formatting, lists, code blocks, quotes, and tables`() {
        val md = """
            # Title

            Hello **bold** and *italic* with `code` and [link](https://example.com).

            > Quoted note

            - Item A
            - Item B

            1. First
            2. Second

            ```kotlin
            val x = 1
            ```

            | Name | Score |
            | --- | --- |
            | Alice | 10 |
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)

        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals(1, (blocks[0] as MarkdownBlock.Heading).level)

        val paragraph = blocks[1] as MarkdownBlock.Paragraph
        assertTrue(paragraph.spans.any { it is MarkdownSpan.Bold })
        assertTrue(paragraph.spans.any { it is MarkdownSpan.Italic })
        assertTrue(paragraph.spans.any { it is MarkdownSpan.Code && it.value == "code" })
        assertTrue(paragraph.spans.any { it is MarkdownSpan.Link && it.url == "https://example.com" })

        assertTrue(blocks[2] is MarkdownBlock.BlockQuote)
        assertEquals(2, (blocks[3] as MarkdownBlock.BulletList).items.size)
        assertEquals(2, (blocks[4] as MarkdownBlock.OrderedList).items.size)

        val codeBlock = blocks[5] as MarkdownBlock.CodeBlock
        assertEquals("kotlin", codeBlock.language)
        assertEquals("val x = 1", codeBlock.code)

        val table = blocks[6] as MarkdownBlock.Table
        assertEquals(2, table.headers.size)
        assertEquals(1, table.rows.size)
    }
}
