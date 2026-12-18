package com.armanmaurya.archiv.feature.viewer.csv

data class CsvTableData(
    val headers: List<String>,
    val rows: List<List<String>>,
    val columnCount: Int
)

/**
 * RFC-4180 compliant CSV/TSV parser supporting quoted fields, escaped quotes, and multiline cells.
 */
object CsvParser {

    fun parse(content: String, isTsv: Boolean = false): CsvTableData {
        if (content.isBlank()) {
            return CsvTableData(headers = emptyList(), rows = emptyList(), columnCount = 0)
        }
        val delimiter = if (isTsv) '\t' else detectDelimiter(content)
        val parsedRows = parseRows(content, delimiter)
        if (parsedRows.isEmpty()) {
            return CsvTableData(headers = emptyList(), rows = emptyList(), columnCount = 0)
        }

        val maxCols = parsedRows.maxOfOrNull { it.size } ?: 0
        val normalized = parsedRows.map { row ->
            if (row.size == maxCols) row else row + List(maxCols - row.size) { "" }
        }
        val headers = normalized.first()
        val dataRows = normalized.drop(1)
        return CsvTableData(headers = headers, rows = dataRows, columnCount = maxCols)
    }

    private fun detectDelimiter(content: String): Char {
        val firstLine = content.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val commaCount = firstLine.count { it == ',' }
        val tabCount = firstLine.count { it == '\t' }
        val semiCount = firstLine.count { it == ';' }
        return when {
            tabCount > commaCount && tabCount >= semiCount -> '\t'
            semiCount > commaCount && commaCount == 0 -> ';'
            else -> ','
        }
    }

    private fun parseRows(content: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < content.length) {
            val ch = content[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < content.length && content[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < content.length && content[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }

        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow)
        }
        return rows
    }
}
