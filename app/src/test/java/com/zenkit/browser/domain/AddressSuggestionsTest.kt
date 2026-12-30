package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AddressSuggestionsTest {

    private fun bookmark(id: String, title: String, url: String) =
        Bookmark(id = id, title = title, url = url, createdAt = 1L)

    private fun history(id: String, title: String, url: String) =
        HistoryEntry(id = id, title = title, url = url, visitedAt = 1L)

    @Test
    fun blankQueryOrNonPositiveLimitReturnsEmpty() {
        val bm = listOf(bookmark("b1", "Example", "https://example.com"))
        val hs = listOf(history("h1", "Example", "https://example.com"))
        assertTrue(AddressSuggestions.suggest("", bm, hs).isEmpty())
        assertTrue(AddressSuggestions.suggest("   ", bm, hs).isEmpty())
        assertTrue(AddressSuggestions.suggest("example", bm, hs, limit = 0).isEmpty())
        assertTrue(AddressSuggestions.suggest("example", bm, hs, limit = -1).isEmpty())
    }

    @Test
    fun noMatchReturnsEmpty() {
        val bm = listOf(bookmark("b1", "Example", "https://example.com"))
        val hs = listOf(history("h1", "Kotlin", "https://kotlinlang.org"))
        assertTrue(AddressSuggestions.suggest("zzz", bm, hs).isEmpty())
    }

    @Test
    fun matchesTitleAndUrlCaseInsensitively() {
        val bm = listOf(bookmark("b1", "Example Site", "https://example.com"))
        val hs = listOf(history("h1", "Kotlin 文档", "https://kotlinlang.org/docs"))
        assertEquals(listOf("https://example.com"), AddressSuggestions.suggest("EXA", bm, hs).map { it.url })
        assertEquals(listOf("https://kotlinlang.org/docs"), AddressSuggestions.suggest("KOTLIN", bm, hs).map { it.url })
    }

    @Test
    fun ranksExactUrlBeforePrefixBeforeTitleBeforeContains() {
        val bm = listOf(
            bookmark("b1", "Alpha Blog", "https://alpha-blog.test"),
            bookmark("b2", "Other", "https://other.test/alpha"),
            bookmark("b3", "alpha", "https://alpha-site.test"),
            bookmark("b4", "My Alpha", "https://my.test"),
        )
        val result = AddressSuggestions.suggest("alpha", bm, emptyList()).map { it.url }
        assertEquals(
            listOf(
                "https://alpha-blog.test",
                "https://alpha-site.test",
                "https://other.test/alpha",
                "https://my.test",
            ),
            result,
        )
    }

    @Test
    fun exactUrlOrBareHostWins() {
        val bm = listOf(
            bookmark("b1", "A", "https://example.com/about"),
            bookmark("b2", "B", "https://example.com"),
        )
        val result = AddressSuggestions.suggest("example.com", bm, emptyList())
        assertEquals("https://example.com", result.first().url)
    }

    @Test
    fun bookmarkWinsDuplicateUrlOverHistory() {
        val bm = listOf(bookmark("b1", "书签标题", "https://example.com"))
        val hs = listOf(history("h1", "历史标题", "https://example.com"))
        val result = AddressSuggestions.suggest("example", bm, hs)
        assertEquals(1, result.size)
        assertEquals(SuggestionSource.BOOKMARK, result.first().source)
        assertEquals("书签标题", result.first().title)
    }

    @Test
    fun historyStillMatchesWhenBookmarkDoesNot() {
        val bm = listOf(bookmark("b1", "Alpha", "https://foo.test"))
        val hs = listOf(history("h1", "Beta 首页", "https://foo.test"))
        val result = AddressSuggestions.suggest("Bet", bm, hs)
        assertEquals(1, result.size)
        assertEquals(SuggestionSource.HISTORY, result.first().source)
        assertEquals("Beta 首页", result.first().title)
    }

    @Test
    fun tiesPreferBookmarksThenOriginalOrder() {
        val bm = listOf(bookmark("b1", "Kotlin 一", "https://a.test/k"))
        val hs = listOf(
            history("h1", "Kotlin 二", "https://b.test/k"),
            history("h2", "Kotlin 三", "https://c.test/k"),
        )
        val result = AddressSuggestions.suggest("kotlin", bm, hs).map { it.url }
        assertEquals(listOf("https://a.test/k", "https://b.test/k", "https://c.test/k"), result)
    }

    @Test
    fun respectsLimit() {
        val hs = (1..10).map { history("h$it", "Kotlin $it", "https://k$it.test") }
        assertEquals(6, AddressSuggestions.suggest("kotlin", emptyList(), hs).size)
        assertEquals(2, AddressSuggestions.suggest("kotlin", emptyList(), hs, limit = 2).size)
    }

    @Test
    fun blankTitleFallsBackToUrl() {
        val bm = listOf(bookmark("b1", "", "https://blank-title.test"))
        val result = AddressSuggestions.suggest("blank", bm, emptyList())
        assertEquals("https://blank-title.test", result.first().title)
    }
}
