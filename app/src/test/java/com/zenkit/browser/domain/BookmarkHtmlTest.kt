package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BookmarkHtmlTest {

    private fun ids(): () -> String {
        var n = 0
        return { "id-${++n}" }
    }

    private val chromeSample = """
        <!DOCTYPE NETSCAPE-Bookmark-file-1>
        <!-- This is an automatically generated file. -->
        <META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">
        <TITLE>Bookmarks</TITLE>
        <H1>Bookmarks</H1>
        <DL><p>
            <DT><H3 ADD_DATE="1700000000" LAST_MODIFIED="1700000001">收藏夹栏</H3>
            <DL><p>
                <DT><A HREF="https://example.com/?a=1&amp;b=2" ADD_DATE="1700000100" ICON="data:image/png;base64,AAA=">Example &amp; Co</A>
                <DT><A HREF='https://kotlinlang.org/docs' add_date='1700000200'>Kotlin &lt;文档&gt;</A>
                <DT><A HREF=https://noquote.example.com/path>No Quote</A>
                <DT><A HREF="javascript:alert(1)">书签脚本</A>
                <DT><A HREF="place:type=6&amp;sort=14">Firefox 智能书签</A>
                <DT><A HREF="">空链接</A>
                <DT><A HREF="https://example.com/?a=1&amp;b=2">重复项</A>
                <DT><A HREF="https://tiny.example.com" >   </A>
            </DL><p>
        </DL><p>
    """.trimIndent()

    @Test
    fun parseReadsNetscapeFileAndSkipsInvalidAndDuplicateLinks() {
        val parsed = BookmarkHtml.parse(chromeSample)
        assertEquals(
            listOf(
                BookmarkHtml.Entry("Example & Co", "https://example.com/?a=1&b=2", 1700000100000L),
                BookmarkHtml.Entry("Kotlin <文档>", "https://kotlinlang.org/docs", 1700000200000L),
                BookmarkHtml.Entry("No Quote", "https://noquote.example.com/path", null),
                BookmarkHtml.Entry("https://tiny.example.com", "https://tiny.example.com", null),
            ),
            parsed.entries,
        )
        // javascript: / place: / 空链接 / 重复链接
        assertEquals(4, parsed.skipped)
    }

    @Test
    fun parseSupportsNumericEntitiesAndFileUrls() {
        val parsed = BookmarkHtml.parse(
            "<A HREF=\"file:///android_asset/about.html\" ADD_DATE=\"0\">&#25968;&#x636E; &#8212; 页面&nbsp;</A>",
        )
        assertEquals(
            listOf(BookmarkHtml.Entry("数据 — 页面", "file:///android_asset/about.html", null)),
            parsed.entries,
        )
        assertEquals(0, parsed.skipped)
    }

    @Test
    fun parseReturnsEmptyForNonBookmarkHtml() {
        val parsed = BookmarkHtml.parse("<html><body><p>hello</p></body></html>")
        assertTrue(parsed.entries.isEmpty())
        assertEquals(0, parsed.skipped)
    }

    @Test
    fun renderWritesStandardFormatAndEscapesSpecialChars() {
        val bookmarks = listOf(
            Bookmark("b1", "A & B <\"测试\">", "https://example.com/?x=1&y=2", 1700000100000L),
            Bookmark("b2", "   ", "https://fallback.example.com", 1700000000999L),
            Bookmark("b3", "空链接", "   ", 1L),
        )
        val html = BookmarkHtml.render(bookmarks)
        assertTrue(html.startsWith("<!DOCTYPE NETSCAPE-Bookmark-file-1>"))
        assertTrue(html.contains("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">"))
        assertTrue(html.contains("<DT><A HREF=\"https://example.com/?x=1&amp;y=2\" ADD_DATE=\"1700000100\">A &amp; B &lt;&quot;测试&quot;&gt;</A>"))
        assertTrue(html.contains("<DT><A HREF=\"https://fallback.example.com\" ADD_DATE=\"1700000000\">https://fallback.example.com</A>"))
        assertTrue(!html.contains("空链接"))
    }

    @Test
    fun renderThenParseRoundTripsBookmarks() {
        val original = listOf(
            Bookmark("b1", "Kotlin 文档", "https://kotlinlang.org/docs?a=1&b=2", 1700000100000L),
            Bookmark("b2", "Example <主页> \"引号\"", "https://example.com/", 1700000200000L),
            Bookmark("b3", "本地说明页", "file:///android_asset/about.html", 1700000300000L),
        )
        val parsed = BookmarkHtml.parse(BookmarkHtml.render(original))
        assertEquals(0, parsed.skipped)
        val merged = BookmarkHtml.merge(emptyList(), parsed.entries, now = 5000L, idGen = ids())
        assertEquals(
            original.map { it.copy(id = "", createdAt = it.createdAt) },
            merged.bookmarks.map { it.copy(id = "", createdAt = it.createdAt) },
        )
        assertEquals(original.map { it.url }, merged.bookmarks.map { it.url })
        assertEquals(original.map { it.title }, merged.bookmarks.map { it.title })
        assertEquals(original.map { it.createdAt }, merged.bookmarks.map { it.createdAt })
        assertEquals(3, merged.added)
        assertEquals(0, merged.updated)
    }

    @Test
    fun mergeAddsNewBeforeExistingUpdatesDuplicatesAndKeepsOrder() {
        val existing = listOf(
            Bookmark("old-1", "旧标题", "https://b.com", 100L),
            Bookmark("old-2", "只读文档", "https://keep.com", 200L),
        )
        val entries = listOf(
            BookmarkHtml.Entry("站点 A", "https://a.com", 1000L),
            BookmarkHtml.Entry("新标题 B", "https://b.com", 2000L),
            BookmarkHtml.Entry("站点 C", "https://c.com", null),
        )
        val gen = ids()
        val merged = BookmarkHtml.merge(existing, entries, now = 9999L, idGen = gen)

        assertEquals(2, merged.added)
        assertEquals(1, merged.updated)
        assertEquals(
            listOf("https://a.com", "https://b.com", "https://c.com", "https://keep.com"),
            merged.bookmarks.map { it.url },
        )
        val updated = merged.bookmarks.first { it.url == "https://b.com" }
        assertEquals("新标题 B", updated.title)
        // 已存在书签保留原 ID 与创建时间
        assertEquals("old-1", updated.id)
        assertEquals(100L, updated.createdAt)
        val addedA = merged.bookmarks.first { it.url == "https://a.com" }
        assertEquals(1000L, addedA.createdAt)
        val addedC = merged.bookmarks.first { it.url == "https://c.com" }
        assertEquals(9999L, addedC.createdAt)
    }

    @Test
    fun mergeEmptyEntriesKeepsExistingList() {
        val existing = listOf(Bookmark("1", "A", "https://a.com", 1L))
        val merged = BookmarkHtml.merge(existing, emptyList(), now = 10L, idGen = ids())
        assertEquals(existing, merged.bookmarks)
        assertEquals(0, merged.added)
        assertEquals(0, merged.updated)
        assertNull(merged.bookmarks.getOrNull(1))
    }
}
