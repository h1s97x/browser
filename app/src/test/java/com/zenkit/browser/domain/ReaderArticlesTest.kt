package com.zenkit.browser.domain

import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ReaderArticlesTest {

    private fun record(kind: Char, text: String): String =
        "$kind." + URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    private fun quoted(payload: String): String = "\"" + payload + "\""

    private fun longText(length: Int = 130): String = "这是一段用于测试的正文内容。".repeat(length / 14 + 1).take(length)

    @Test
    fun decodesTitleAndBlocksInOrder() {
        val payload = listOf(
            record('T', "文章标题"),
            record('H', "第一节"),
            record('P', longText()),
            record('Q', "一句引用"),
            record('L', "列表项"),
        ).joinToString(",")
        val article = ReaderArticles.decodeResult(quoted(payload), "回退标题", "https://a.example/post")
        assertNotNull(article)
        assertEquals("文章标题", article.title)
        assertEquals("https://a.example/post", article.sourceUrl)
        assertEquals(4, article.blocks.size)
        assertEquals(ReaderBlockType.HEADING, article.blocks[0].type)
        assertEquals("第一节", article.blocks[0].text)
        assertEquals(ReaderBlockType.PARAGRAPH, article.blocks[1].type)
        assertEquals(ReaderBlockType.QUOTE, article.blocks[2].type)
        assertEquals(ReaderBlockType.LIST_ITEM, article.blocks[3].type)
    }

    @Test
    fun decodesUtf8PercentEscapesAndEncodedComma() {
        val text = longText() + "，含逗号,与百分号%的正文"
        val payload = record('P', text)
        val article = ReaderArticles.decodeResult(quoted(payload), "", "https://a.example/")
        assertNotNull(article)
        assertEquals(text, article.blocks.single().text)
    }

    @Test
    fun returnsNullForNullOrNonStringResult() {
        assertNull(ReaderArticles.decodeResult(null, "t", "https://a.example/"))
        assertNull(ReaderArticles.decodeResult("null", "t", "https://a.example/"))
        assertNull(ReaderArticles.decodeResult("123", "t", "https://a.example/"))
        assertNull(ReaderArticles.decodeResult("\"unterminated", "t", "https://a.example/"))
    }

    @Test
    fun returnsNullForEmptyOrTooShortContent() {
        assertNull(ReaderArticles.decodeResult("\"\"", "t", "https://a.example/"))
        val short = ReaderArticles.decodeResult(quoted(record('P', "太短了")), "t", "https://a.example/")
        assertNull(short)
        val onlyTitle = ReaderArticles.decodeResult(quoted(record('T', longText())), "t", "https://a.example/")
        assertNull(onlyTitle)
    }

    @Test
    fun titleFallsBackToProvidedThenHost() {
        val payload = record('P', longText())
        val withFallback = ReaderArticles.decodeResult(quoted(payload), "页面标题", "https://a.example/x")
        assertEquals("页面标题", withFallback?.title)
        val withHost = ReaderArticles.decodeResult(quoted(payload), " ", "https://a.example/x")
        assertEquals("a.example", withHost?.title)
    }

    @Test
    fun unescapesJsonUnicodeEscapes() {
        // \u6D4B\u8BD5 = “测试”，\u002C = 记录分隔逗号
        val raw = "\"T.\\u6D4B\\u8BD5\\u002C" + record('P', longText()) + "\""
        val article = ReaderArticles.decodeResult(raw, "", "https://a.example/")
        assertEquals("测试", article?.title)
        assertEquals(1, article?.blocks?.size)
    }

    @Test
    fun returnsNullForInvalidJsonEscapes() {
        assertNull(ReaderArticles.decodeResult("\"T.\\q123\"", "t", "https://a.example/"))
        assertNull(ReaderArticles.decodeResult("\"T.\\u12\"", "t", "https://a.example/"))
        assertNull(ReaderArticles.decodeResult("\"T.\\uZZZZ\"", "t", "https://a.example/"))
    }

    @Test
    fun capsBlocksAtMax() {
        val records = (1..ReaderArticles.MAX_BLOCKS + 5).map { record('P', longText(20)) }
        val article = ReaderArticles.decodeResult(quoted(records.joinToString(",")), "t", "https://a.example/")
        assertNotNull(article)
        assertEquals(ReaderArticles.MAX_BLOCKS, article.blocks.size)
    }

    @Test
    fun skipsMalformedRecords() {
        val payload = listOf(
            "X",
            "P" + longText(),
            record('Z', longText()),
            record('P', "   "),
            record('P', longText()),
        ).joinToString(",")
        val article = ReaderArticles.decodeResult(quoted(payload), "t", "https://a.example/")
        assertNotNull(article)
        assertEquals(1, article.blocks.size)
    }
}
