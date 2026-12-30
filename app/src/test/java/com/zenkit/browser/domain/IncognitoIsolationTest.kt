package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IncognitoIsolationTest {

    @Test
    fun cookieUrlsNormalizeDedupeAndDropPaths() {
        val urls = listOf(
            "https://Example.com/path?q=1",
            "http://example.com:80/a",
            "https://example.com:443/b",
            "https://example.com/other",
            "https://user:pw@sub.example.com:8443/x",
            "http://[::1]:8080/index.html",
            "file:///android_asset/about.html",
            "about:blank",
            "",
            "  https://lower.example.org  ",
        )
        assertEquals(
            listOf(
                "https://example.com",
                "http://example.com",
                "https://sub.example.com:8443",
                "http://[::1]:8080",
                "https://lower.example.org",
            ),
            CookieSnapshot.cookieUrls(urls),
        )
    }

    @Test
    fun cookieUrlsSkipsEmptyAuthorityAndBlankSchemeHost() {
        assertTrue(CookieSnapshot.cookieUrls(listOf("https://", "http:///path", "https://:8080/x")).isEmpty())
    }

    @Test
    fun encodeDecodeRoundTripWithEscapes() {
        val entries = listOf(
            CookieSnapshotEntry("https://example.com", "sid=abc; theme=dark"),
            CookieSnapshotEntry("http://a.test", "x=1|2%3B\nline"),
        )
        val encoded = CookieSnapshot.encode(entries)
        assertTrue(encoded.startsWith("v1\n"))
        assertEquals(entries, CookieSnapshot.decode(encoded))
    }

    @Test
    fun decodeIgnoresBadVersionAndBrokenLines() {
        assertTrue(CookieSnapshot.decode(null).isEmpty())
        assertTrue(CookieSnapshot.decode("").isEmpty())
        assertTrue(CookieSnapshot.decode("v2\nhttps://a.com|sid=1").isEmpty())
        assertEquals(
            listOf(CookieSnapshotEntry("https://a.com", "sid=1")),
            CookieSnapshot.decode("v1\nhttps://a.com|sid=1\nbroken\nhttps://b.com|\n|sid=2\n"),
        )
    }

    @Test
    fun splitCookiePairsFiltersAttributesAndEmptyParts() {
        assertEquals(
            listOf("sid=abc", "theme=dark", "flag="),
            CookieSnapshot.splitCookiePairs("sid=abc; theme=dark; Path=/; Domain=.example.com; flag=; Secure; Expires=Wed; \$Version=1"),
        )
        assertTrue(CookieSnapshot.splitCookiePairs("").isEmpty())
        assertTrue(CookieSnapshot.splitCookiePairs("Path=/; Secure").isEmpty())
    }
}
