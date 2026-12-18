package com.armanmaurya.archiv.feature.viewer.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveTreeHelperTest {

    @Test
    fun `sanitizeEntryPath blocks path traversal and normalizes slashes`() {
        assertNull(ArchiveTreeHelper.sanitizeEntryPath("../secret.txt"))
        assertNull(ArchiveTreeHelper.sanitizeEntryPath("docs/../../etc/passwd"))
        assertNull(ArchiveTreeHelper.sanitizeEntryPath("/"))
        assertEquals("docs/readme.md", ArchiveTreeHelper.sanitizeEntryPath("/docs\\./readme.md"))
    }

    @Test
    fun `listChildren synthesizes implicit folders, sorts directories first, and filters search`() {
        val entries = listOf(
            ArchiveEntryInfo("b.txt", "b.txt", 10L, 5L, isDirectory = false),
            ArchiveEntryInfo("docs/sub/guide.md", "guide.md", 20L, 10L, isDirectory = false),
            ArchiveEntryInfo("docs/intro.txt", "intro.txt", 15L, 8L, isDirectory = false)
        )

        val root = ArchiveTreeHelper.listChildren(entries, currentPath = "", query = "")
        assertEquals(2, root.size)
        assertTrue(root[0].isDirectory)
        assertEquals("docs", root[0].name)
        assertEquals("b.txt", root[1].name)

        val docs = ArchiveTreeHelper.listChildren(entries, currentPath = "docs", query = "")
        assertEquals(2, docs.size)
        assertEquals("sub", docs[0].name)
        assertTrue(docs[0].isDirectory)
        assertEquals("intro.txt", docs[1].name)

        val search = ArchiveTreeHelper.listChildren(entries, currentPath = "", query = "guide")
        assertEquals(1, search.size)
        assertEquals("docs/sub/guide.md", search[0].fullPath)
    }
}
