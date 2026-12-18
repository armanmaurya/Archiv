package com.armanmaurya.archiv.feature.viewer.markdown

sealed interface MarkdownSpan {
    data class Text(val value: String) : MarkdownSpan
    data class Bold(val children: List<MarkdownSpan>) : MarkdownSpan
    data class Italic(val children: List<MarkdownSpan>) : MarkdownSpan
    data class Code(val value: String) : MarkdownSpan
    data class Link(val url: String, val children: List<MarkdownSpan>) : MarkdownSpan
}

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val spans: List<MarkdownSpan>) : MarkdownBlock
    data class Paragraph(val spans: List<MarkdownSpan>) : MarkdownBlock
    data class CodeBlock(val language: String?, val code: String) : MarkdownBlock
    data class BlockQuote(val blocks: List<MarkdownBlock>) : MarkdownBlock
    data class BulletList(val items: List<List<MarkdownBlock>>) : MarkdownBlock
    data class OrderedList(val startNumber: Int, val items: List<List<MarkdownBlock>>) : MarkdownBlock
    data class Table(val headers: List<List<MarkdownSpan>>, val rows: List<List<List<MarkdownSpan>>>) : MarkdownBlock
    data object Divider : MarkdownBlock
}
