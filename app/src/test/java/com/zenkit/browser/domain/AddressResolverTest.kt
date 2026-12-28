package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AddressResolverTest {

    @Test
    fun blankInputReturnsNull() {
        assertNull(AddressResolver.resolve("", SearchEngine.BAIDU))
        assertNull(AddressResolver.resolve("   ", SearchEngine.BAIDU))
        assertNull(AddressResolver.resolveUrl("  ", SearchEngine.BAIDU))
    }

    @Test
    fun fullSchemeUrlsPassThrough() {
        assertEquals(
            AddressInput.Url("https://example.com/a?b=1#c"),
            AddressResolver.resolve("https://example.com/a?b=1#c", SearchEngine.BAIDU),
        )
        assertEquals(
            AddressInput.Url("http://10.0.2.2:8000/page.html"),
            AddressResolver.resolve("http://10.0.2.2:8000/page.html", SearchEngine.BAIDU),
        )
        assertEquals(
            AddressInput.Url("file:///android_asset/about.html"),
            AddressResolver.resolve("file:///android_asset/about.html", SearchEngine.BAIDU),
        )
        assertEquals(
            AddressInput.Url("about:blank"),
            AddressResolver.resolve("about:blank", SearchEngine.BAIDU),
        )
        assertEquals(
            AddressInput.Url("HTTPS://Example.com"),
            AddressResolver.resolve("  HTTPS://Example.com  ", SearchEngine.BAIDU),
        )
    }

    @Test
    fun bareHostsGetHttpPrefix() {
        assertEquals(AddressInput.Url("http://example.com"), AddressResolver.resolve("example.com", SearchEngine.BAIDU))
        assertEquals(
            AddressInput.Url("http://example.com/path?x=1"),
            AddressResolver.resolve("example.com/path?x=1", SearchEngine.BAIDU),
        )
        assertEquals(AddressInput.Url("http://localhost"), AddressResolver.resolve("localhost", SearchEngine.BAIDU))
        assertEquals(AddressInput.Url("http://localhost:8080"), AddressResolver.resolve("localhost:8080", SearchEngine.BAIDU))
        assertEquals(
            AddressInput.Url("http://192.168.1.1:8080/index"),
            AddressResolver.resolve("192.168.1.1:8080/index", SearchEngine.BAIDU),
        )
        assertEquals(AddressInput.Url("http://10.0.2.2"), AddressResolver.resolve("10.0.2.2", SearchEngine.BAIDU))
        assertEquals(
            AddressInput.Url("http://example.com:8080"),
            AddressResolver.resolve("example.com:8080", SearchEngine.BAIDU),
        )
        assertEquals(
            AddressInput.Url("http://中文.中国"),
            AddressResolver.resolve("中文.中国", SearchEngine.BAIDU),
        )
    }

    @Test
    fun wordsAndNonHostsGoToSearch() {
        assertEquals(AddressInput.Search("hello world"), AddressResolver.resolve("hello world", SearchEngine.BAIDU))
        assertEquals(AddressInput.Search("hello"), AddressResolver.resolve("hello", SearchEngine.BAIDU))
        assertEquals(AddressInput.Search("kotlin 教程"), AddressResolver.resolve("  kotlin   教程 ", SearchEngine.BAIDU))
        assertEquals(AddressInput.Search("3.14"), AddressResolver.resolve("3.14", SearchEngine.BAIDU))
        assertEquals(AddressInput.Search("ftp://example.com"), AddressResolver.resolve("ftp://example.com", SearchEngine.BAIDU))
        assertEquals(AddressInput.Search("not..a..host"), AddressResolver.resolve("not..a..host", SearchEngine.BAIDU))
        assertEquals(AddressInput.Search(".example.com"), AddressResolver.resolve(".example.com", SearchEngine.BAIDU))
        assertEquals(AddressInput.Search("999.1.1.1"), AddressResolver.resolve("999.1.1.1", SearchEngine.BAIDU))
    }

    @Test
    fun searchUsesSelectedEngine() {
        val expected = "https://cn.bing.com/search?q=%E6%B5%8F%E8%A7%88%E5%99%A8+%E6%B5%8B%E8%AF%95"
        assertEquals(expected, AddressResolver.resolveUrl("浏览器 测试", SearchEngine.BING))
    }

    @Test
    fun homepageNormalization() {
        assertNull(AddressResolver.normalizeHomepageUrl(""))
        assertNull(AddressResolver.normalizeHomepageUrl("   "))
        assertNull(AddressResolver.normalizeHomepageUrl("hello world"))
        assertNull(AddressResolver.normalizeHomepageUrl("not a url"))
        assertEquals("http://example.com", AddressResolver.normalizeHomepageUrl(" example.com "))
        assertEquals("https://example.com", AddressResolver.normalizeHomepageUrl("https://example.com"))
        assertEquals("http://10.0.2.2:8000", AddressResolver.normalizeHomepageUrl("10.0.2.2:8000"))
        assertEquals("file:///android_asset/about.html", AddressResolver.normalizeHomepageUrl("file:///android_asset/about.html"))
    }
}
