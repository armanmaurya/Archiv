package com.armanmaurya.archiv.feature.viewer.markdown

import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

/**
 * Parses CommonMark + GFM tables into lightweight Compose-friendly [MarkdownBlock] nodes.
 */
object MarkdownParser {

    private val parser: Parser by lazy {
        Parser.builder()
            .extensions(listOf(TablesExtension.create()))
            .build()
    }

    fun parse(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()
        val document = parser.parse(markdown)
        return collectBlocks(document)
    }

    private fun collectBlocks(parent: Node): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        var child = parent.firstChild
        while (child != null) {
            toBlock(child)?.let { blocks.add(it) }
            child = child.next
        }
        return blocks
    }

    private fun toBlock(node: Node): MarkdownBlock? {
        return when (node) {
            is Heading -> MarkdownBlock.Heading(node.level, collectSpans(node))
            is Paragraph -> MarkdownBlock.Paragraph(collectSpans(node))
            is FencedCodeBlock -> MarkdownBlock.CodeBlock(
                language = node.info?.takeIf { it.isNotBlank() },
                code = node.literal.trimEnd('\n')
            )
            is IndentedCodeBlock -> MarkdownBlock.CodeBlock(
                language = null,
                code = node.literal.trimEnd('\n')
            )
            is BlockQuote -> MarkdownBlock.BlockQuote(collectBlocks(node))
            is BulletList -> MarkdownBlock.BulletList(collectListItems(node))
            is OrderedList -> MarkdownBlock.OrderedList(
                startNumber = node.markerStartNumber ?: 1,
                items = collectListItems(node)
            )
            is TableBlock -> parseTable(node)
            is ThematicBreak -> MarkdownBlock.Divider
            else -> null
        }
    }

    private fun collectListItems(listNode: Node): List<List<MarkdownBlock>> {
        val items = mutableListOf<List<MarkdownBlock>>()
        var child = listNode.firstChild
        while (child != null) {
            if (child is ListItem) {
                items.add(collectBlocks(child))
            }
            child = child.next
        }
        return items
    }

    private fun parseTable(table: TableBlock): MarkdownBlock.Table {
        var headers: List<List<MarkdownSpan>> = emptyList()
        val rows = mutableListOf<List<List<MarkdownSpan>>>()

        var section = table.firstChild
        while (section != null) {
            when (section) {
                is TableHead -> {
                    val row = section.firstChild as? TableRow
                    if (row != null) {
                        headers = collectTableCells(row)
                    }
                }
                is TableBody -> {
                    var row = section.firstChild
                    while (row != null) {
                        if (row is TableRow) {
                            rows.add(collectTableCells(row))
                        }
                        row = row.next
                    }
                }
            }
            section = section.next
        }

        return MarkdownBlock.Table(headers = headers, rows = rows)
    }

    private fun collectTableCells(row: TableRow): List<List<MarkdownSpan>> {
        val cells = mutableListOf<List<MarkdownSpan>>()
        var cell = row.firstChild
        while (cell != null) {
            if (cell is TableCell) {
                cells.add(collectSpans(cell))
            }
            cell = cell.next
        }
        return cells
    }

    private fun collectSpans(parent: Node): List<MarkdownSpan> {
        val spans = mutableListOf<MarkdownSpan>()
        var child = parent.firstChild
        while (child != null) {
            when (child) {
                is Text -> spans.add(MarkdownSpan.Text(child.literal))
                is SoftLineBreak -> spans.add(MarkdownSpan.Text(" "))
                is HardLineBreak -> spans.add(MarkdownSpan.Text("\n"))
                is StrongEmphasis -> spans.add(MarkdownSpan.Bold(collectSpans(child)))
                is Emphasis -> spans.add(MarkdownSpan.Italic(collectSpans(child)))
                is Code -> spans.add(MarkdownSpan.Code(child.literal))
                is Link -> spans.add(MarkdownSpan.Link(child.destination, collectSpans(child)))
                else -> spans.addAll(collectSpans(child))
            }
            child = child.next
        }
        return spans
    }
}
