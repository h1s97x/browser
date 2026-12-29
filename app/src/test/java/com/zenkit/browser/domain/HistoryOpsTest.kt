package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HistoryOpsTest {

    private fun ids(): () -> String {
        var n = 0
        return { "h-${++n}" }
    }

    @Test
    fun onlyHttpAndHttpsAreRecordable() {
        assertTrue(HistoryOps.isRecordable("http://10.0.2.2:8000/"))
        assertTrue(HistoryOps.isRecordable("https://example.com"))
        assertFalse(HistoryOps.isRecordable("about:blank"))
        assertFalse(HistoryOps.isRecordable("file:///android_asset/about.html"))
        assertFalse(HistoryOps.isRecordable("content://x"))
        assertFalse(HistoryOps.isRecordable(""))
    }

    @Test
    fun recordIgnoresNonWebUrls() {
        val list = HistoryOps.record(emptyList(), "about:blank", "空白", 1L, ids())
        assertTrue(list.isEmpty())
        val same = HistoryOps.record(list, "file:///a.html", "本地", 2L, ids())
        assertTrue(same.isEmpty())
    }

    @Test
    fun recordDeduplicatesByUrlAndRefreshesTime() {
        val gen = ids()
        var list = HistoryOps.record(emptyList(), "https://a.com", "A", 100L, gen)
        list = HistoryOps.record(list, "https://b.com", "B", 200L, gen)
        list = HistoryOps.record(list, "https://a.com", "A 新标题", 300L, gen)
        assertEquals(2, list.size)
        assertEquals("https://a.com", list[0].url)
        assertEquals("A 新标题", list[0].title)
        assertEquals(300L, list[0].visitedAt)
        assertEquals("h-1", list[0].id)
        assertEquals("https://b.com", list[1].url)
    }

    @Test
    fun recordKeepsOldTitleWhenNewTitleBlank() {
        val gen = ids()
        var list = HistoryOps.record(emptyList(), "https://a.com", "原标题", 100L, gen)
        list = HistoryOps.record(list, "https://a.com", "   ", 200L, gen)
        assertEquals("原标题", list[0].title)
        assertEquals(200L, list[0].visitedAt)
    }

    @Test
    fun recordFallsBackToUrlWhenNoTitle() {
        val list = HistoryOps.record(emptyList(), "https://a.com", "", 100L, ids())
        assertEquals("https://a.com", list[0].title)
    }

    @Test
    fun recordRespectsLimit() {
        val gen = ids()
        var list = emptyList<HistoryEntry>()
        for (i in 1..5) {
            list = HistoryOps.record(list, "https://site$i.com", "S$i", i.toLong(), gen, limit = 3)
        }
        assertEquals(listOf("https://site5.com", "https://site4.com", "https://site3.com"), list.map { it.url })
    }

    @Test
    fun removeSearchClear() {
        val gen = ids()
        var list = HistoryOps.record(emptyList(), "https://a.com", "Alpha", 1L, gen)
        list = HistoryOps.record(list, "https://b.com", "Beta", 2L, gen)
        assertEquals(listOf("https://b.com"), HistoryOps.remove(list, "h-1").map { it.url })
        assertEquals(listOf("https://a.com"), HistoryOps.search(list, "alpha").map { it.url })
        assertEquals(listOf("https://b.com"), HistoryOps.search(list, "B.COM").map { it.url })
        assertEquals(2, HistoryOps.search(list, "").size)
        assertTrue(HistoryOps.clear().isEmpty())
    }

    @Test
    fun recordTrimsUrlBeforeDedupe() {
        val gen = ids()
        var list = HistoryOps.record(emptyList(), "  https://a.com  ", "A", 100L, gen)
        assertEquals("https://a.com", list[0].url)
        list = HistoryOps.record(list, "https://a.com", "A2", 200L, gen)
        assertEquals(1, list.size)
        assertEquals("h-1", list[0].id)
    }

    @Test
    fun recordLimitEdgeCases() {
        val gen = ids()
        var list = HistoryOps.record(emptyList(), "https://a.com", "A", 1L, gen, limit = 1)
        list = HistoryOps.record(list, "https://b.com", "B", 2L, gen, limit = 1)
        assertEquals(listOf("https://b.com"), list.map { it.url })
        val none = HistoryOps.record(
            listOf(HistoryEntry("x", "X", "https://x.com", 1L)),
            "https://y.com",
            "Y",
            3L,
            gen,
            limit = 0,
        )
        assertTrue(none.isEmpty())
    }

    @Test
    fun revisitingOldEntryKeepsIdAndTitleAndSchemeIsCaseInsensitive() {
        val gen = ids()
        var list = HistoryOps.record(emptyList(), "https://a.com", "A", 1L, gen)
        list = HistoryOps.record(list, "https://b.com", "B", 2L, gen)
        list = HistoryOps.record(list, "https://a.com", "", 3L, gen)
        assertEquals(listOf("https://a.com", "https://b.com"), list.map { it.url })
        assertEquals("h-1", list[0].id)
        assertEquals("A", list[0].title)
        assertTrue(HistoryOps.isRecordable("  HTTPS://EXAMPLE.COM "))
        assertFalse(HistoryOps.isRecordable("ftp://a.com"))
    }

    @Test
    fun searchIsCaseInsensitiveAndRemoveUnknownKeepsList() {
        val list = listOf(
            HistoryEntry("1", "Kotlin 教程", "https://kotlinlang.org", 1L),
            HistoryEntry("2", "Other", "https://other.com", 2L),
        )
        assertEquals(listOf("1"), HistoryOps.search(list, "  KOTLIN  ").map { it.id })
        assertEquals(list, HistoryOps.search(list, "   "))
        assertTrue(HistoryOps.search(list, "missing").isEmpty())
        assertEquals(list, HistoryOps.remove(list, "unknown"))
    }
}
