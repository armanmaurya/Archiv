package com.armanmaurya.archiv.feature.viewer.csv

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvParserTest {

    @Test
    fun `parse handles quoted commas, escaped quotes, multiline cells, and ragged rows`() {
        val csv = "\"Name\",\"Notes\",\"Amount\"\n\"Doe, Jane\",\"Line 1\nLine 2\",100\n\"Bob \"\"B\"\"\",OK"

        val parsed = CsvParser.parse(csv)

        assertEquals(listOf("Name", "Notes", "Amount"), parsed.headers)
        assertEquals(3, parsed.columnCount)
        assertEquals(2, parsed.rows.size)
        assertEquals(listOf("Doe, Jane", "Line 1\nLine 2", "100"), parsed.rows[0])
        assertEquals(listOf("Bob \"B\"", "OK", ""), parsed.rows[1])
    }

    @Test
    fun `parse detects tab-separated values`() {
        val tsv = "col1\tcol2\nval1\tval2"

        val parsed = CsvParser.parse(tsv, isTsv = true)

        assertEquals(listOf("col1", "col2"), parsed.headers)
        assertEquals(listOf("val1", "val2"), parsed.rows[0])
    }
}
