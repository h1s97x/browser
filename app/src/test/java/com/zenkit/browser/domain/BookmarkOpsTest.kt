package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BookmarkOpsTest {

    private fun ids(): () -> String {
        var n = 0
        return { "id-${++n}" }
    }

    @Test
    fun addPrependsNewestFirst() {
        val gen = ids()
        var list = BookmarkOps.add(emptyList(), " Example ", "https://example.com", 100L, gen)
        list = BookmarkOps.add(list, "", "https://kotlin.org", 200L, gen)
        assertEquals(listOf("id-2", "id-1"), list.map { it.id })
        assertEquals("https://kotlin.org", list[0].title)
        assertEquals("Example", list[1].title)
        assertEquals(100L, list[1].createdAt)
    }

    @Test
    fun addSameUrlUpdatesTitleAndMovesToFront() {
        val gen = ids()
        var list = BookmarkOps.add(emptyList(), "Old", "https://example.com", 100L, gen)
        list = BookmarkOps.add(list, "Other", "https://other.com", 200L, gen)
        list = BookmarkOps.add(list, "New", "https://example.com", 300L, gen)
        assertEquals(2, list.size)
        assertEquals("New", list[0].title)
        assertEquals(100L, list[0].createdAt)
        assertEquals("Other", list[1].title)
    }

    @Test
    fun addIgnoresBlankUrl() {
        val list = BookmarkOps.add(emptyList(), "x", "   ", 1L, ids())
        assertTrue(list.isEmpty())
    }

    @Test
    fun removeDropsMatchingId() {
        val gen = ids()
        val list = BookmarkOps.add(
            BookmarkOps.add(emptyList(), "A", "https://a.com", 1L, gen),
            "B", "https://b.com", 2L, gen,
        )
        val after = BookmarkOps.remove(list, "id-1")
        assertEquals(listOf("id-2"), after.map { it.id })
    }

    @Test
    fun containsMatchesTrimmedUrl() {
        val list = listOf(Bookmark("1", "A", "https://a.com", 1L))
        assertTrue(BookmarkOps.contains(list, " https://a.com "))
        assertFalse(BookmarkOps.contains(list, "https://a.com/x"))
    }

    @Test
    fun searchMatchesTitleOrUrlIgnoringCase() {
        val list = listOf(
            Bookmark("1", "Kotlin 文档", "https://kotlinlang.org", 1L),
            Bookmark("2", "GitHub", "https://github.com", 2L),
        )
        assertEquals(listOf("1"), BookmarkOps.search(list, "kotlin").map { it.id })
        assertEquals(listOf("2"), BookmarkOps.search(list, "GITHUB.COM").map { it.id })
        assertEquals(2, BookmarkOps.search(list, "  ").size)
        assertTrue(BookmarkOps.search(list, "zzz").isEmpty())
    }

    @Test
    fun addTrimsUrlAndFallsBackTitleToUrl() {
        val list = BookmarkOps.add(emptyList(), "   ", "  https://a.com  ", 100L, ids())
        assertEquals(Bookmark("id-1", "https://a.com", "https://a.com", 100L), list.single())

        val same = BookmarkOps.add(list, "New", "https://a.com", 200L, ids())
        assertEquals(1, same.size)
        assertEquals("id-1", same[0].id)
        assertEquals(100L, same[0].createdAt)
        assertEquals("New", same[0].title)
    }

    @Test
    fun removeUnknownIdKeepsListAndBlankQueryReturnsAll() {
        val list = listOf(
            Bookmark("1", "A", "https://a.com", 1L),
            Bookmark("2", "B", "https://b.com", 2L),
        )
        assertEquals(list, BookmarkOps.remove(list, "zzz"))
        assertEquals(list, BookmarkOps.search(list, ""))
        assertFalse(BookmarkOps.contains(list, ""))
    }

    @Test
    fun updateKeepsIdCreatedAtAndPosition() {
        val list = listOf(
            Bookmark("1", "A", "https://a.com", 10L),
            Bookmark("2", "B", "https://b.com", 20L),
            Bookmark("3", "C", "https://c.com", 30L),
        )
        val updated = BookmarkOps.update(list, "2", " B2 ", " https://b2.com ")
        assertEquals(listOf("1", "2", "3"), updated.map { it.id })
        assertEquals(Bookmark("2", "B2", "https://b2.com", 20L), updated[1])
    }

    @Test
    fun updateFallsBackToUrlWhenTitleBlank() {
        val list = listOf(Bookmark("1", "A", "https://a.com", 10L))
        val updated = BookmarkOps.update(list, "1", "   ", "https://a2.com")
        assertEquals("https://a2.com", updated.single().title)
        assertEquals("https://a2.com", updated.single().url)
    }

    @Test
    fun updateIgnoresUnknownIdAndBlankUrl() {
        val list = listOf(Bookmark("1", "A", "https://a.com", 10L))
        assertEquals(list, BookmarkOps.update(list, "zzz", "X", "https://x.com"))
        assertEquals(list, BookmarkOps.update(list, "1", "X", "   "))
    }

    @Test
    fun updateMergesDuplicateUrlIntoEditedEntry() {
        val list = listOf(
            Bookmark("1", "A", "https://a.com", 10L),
            Bookmark("2", "B", "https://b.com", 20L),
            Bookmark("3", "C", "https://c.com", 30L),
        )
        val updated = BookmarkOps.update(list, "1", "A改", "https://b.com")
        assertEquals(listOf("1", "3"), updated.map { it.id })
        assertEquals(Bookmark("1", "A改", "https://b.com", 10L), updated[0])
    }
}
