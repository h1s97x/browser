package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrowserStateCodecTest {

    @Test
    fun shortcutsRoundTripWithSpecialCharacters() {
        val items = listOf(
            Shortcut("id%1", "A|B", "https://example.com/?q=a|b%20c"),
            Shortcut("2", "多行\n标题", "https://example.com"),
        )
        val encoded = BrowserStateCodec.encodeShortcuts(items)
        assertEquals("v1", encoded.lines().first())
        assertEquals(items, BrowserStateCodec.decodeShortcuts(encoded))
    }

    @Test
    fun bookmarksAndHistoryRoundTrip() {
        val bookmarks = listOf(
            Bookmark("b1", "标题|带竖线", "https://a.com", 1700000000000L),
            Bookmark("b2", "100% 纯", "https://b.com/x%20y", 1700000000001L),
        )
        assertEquals(bookmarks, BrowserStateCodec.decodeBookmarks(BrowserStateCodec.encodeBookmarks(bookmarks)))

        val history = listOf(
            HistoryEntry("h1", "A", "https://a.com", 1700000000000L),
            HistoryEntry("h2", "B\nC", "https://b.com", 1700000000001L),
        )
        assertEquals(history, BrowserStateCodec.decodeHistory(BrowserStateCodec.encodeHistory(history)))
    }

    @Test
    fun emptyListsEncodeToVersionHeaderOnly() {
        assertEquals("v1", BrowserStateCodec.encodeBookmarks(emptyList()))
        assertTrue(BrowserStateCodec.decodeBookmarks("v1").isEmpty())
        assertTrue(BrowserStateCodec.decodeHistory("").isEmpty())
        assertTrue(BrowserStateCodec.decodeShortcuts(null).isEmpty())
    }

    @Test
    fun unknownVersionOrGarbageYieldsEmpty() {
        assertTrue(BrowserStateCodec.decodeBookmarks("v2\nb1|A|https://a.com|1").isEmpty())
        assertTrue(BrowserStateCodec.decodeHistory("garbage").isEmpty())
        assertTrue(BrowserStateCodec.decodeShortcuts("v1\nonly|two").isEmpty())
    }

    @Test
    fun malformedLinesAreSkipped() {
        val raw = "v1\nb1|A|https://a.com|100\nbad-line\nb2|B|https://b.com|not-a-number\nb3|C|https://c.com|200\n"
        val decoded = BrowserStateCodec.decodeBookmarks(raw)
        assertEquals(listOf("b1", "b3"), decoded.map { it.id })
    }

    @Test
    fun escapeUnescapeAreInverse() {
        val value = "a%b|c\nd\re%7C"
        val escaped = BrowserStateCodec.escape(value)
        assertEquals("a%25b%7Cc%0Ad%0De%257C", escaped)
        assertEquals(value, BrowserStateCodec.unescape(escaped))
        assertEquals("plain%zz", BrowserStateCodec.unescape("plain%zz"))
    }

    @Test
    fun tabsRoundTripIncludingHomeTabAndSpecialCharacters() {
        val tabs = listOf(
            SavedTab(url = "https://a.com/?q=1|2", title = "标题|带竖线"),
            SavedTab(url = "", title = ""),
            SavedTab(url = "https://b.com", title = "100%\n换行"),
        )
        val encoded = BrowserStateCodec.encodeTabs(tabs)
        assertEquals("v1", encoded.lines().first())
        assertEquals(tabs, BrowserStateCodec.decodeTabs(encoded))
    }

    @Test
    fun tabsDecodeHandlesEmptyAndMalformedInput() {
        assertTrue(BrowserStateCodec.decodeTabs(null).isEmpty())
        assertTrue(BrowserStateCodec.decodeTabs("").isEmpty())
        assertTrue(BrowserStateCodec.decodeTabs("v2\na|b").isEmpty())
        assertEquals(
            listOf(SavedTab(url = "", title = "")),
            BrowserStateCodec.decodeTabs("v1\n|"),
        )
        assertEquals(
            listOf(SavedTab(url = "https://ok.com", title = "OK")),
            BrowserStateCodec.decodeTabs("v1\nbroken-line\nhttps://ok.com|OK"),
        )
    }
}
