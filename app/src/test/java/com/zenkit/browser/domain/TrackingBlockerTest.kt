package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrackingBlockerTest {

    @Test
    fun hostOfParsesHttpAndHttpsUrls() {
        assertEquals("example.com", WebUrls.hostOf("https://example.com/path?q=1#frag"))
        assertEquals("example.com", WebUrls.hostOf("http://Example.COM:8080/"))
        assertEquals("sub.example.com", WebUrls.hostOf("https://sub.example.com"))
        assertEquals("example.com", WebUrls.hostOf("https://user:pass@example.com/"))
        assertNull(WebUrls.hostOf("ftp://example.com"))
        assertNull(WebUrls.hostOf("about:blank"))
        assertNull(WebUrls.hostOf("data:text/plain,hi"))
        assertNull(WebUrls.hostOf("https://"))
        assertNull(WebUrls.hostOf(null))
        assertNull(WebUrls.hostOf("  "))
    }

    @Test
    fun categoryOfMatchesExactHostAndSubdomains() {
        assertEquals(BlockCategory.ADVERTISING, TrackingBlocker.categoryOf("doubleclick.net"))
        assertEquals(BlockCategory.ADVERTISING, TrackingBlocker.categoryOf("ad.doubleclick.net"))
        assertEquals(BlockCategory.ANALYTICS, TrackingBlocker.categoryOf("www.google-analytics.com"))
        assertEquals(BlockCategory.TRACKING, TrackingBlocker.categoryOf("connect.facebook.net"))
        assertEquals(BlockCategory.SOCIAL, TrackingBlocker.categoryOf("platform.twitter.com"))
        assertEquals(BlockCategory.ANALYTICS, TrackingBlocker.categoryOf("HM.BAIDU.COM"))
    }

    @Test
    fun categoryOfDoesNotMatchLookalikeHosts() {
        assertNull(TrackingBlocker.categoryOf("notdoubleclick.net"))
        assertNull(TrackingBlocker.categoryOf("doubleclick.net.evil.com"))
        assertNull(TrackingBlocker.categoryOf("example.com"))
        assertNull(TrackingBlocker.categoryOf(""))
    }

    @Test
    fun shouldBlockThirdPartyTracker() {
        val category = TrackingBlocker.shouldBlock(
            requestUrl = "https://www.google-analytics.com/collect",
            pageUrl = "https://news.example.com/article",
            enabled = true,
            allowedSites = emptySet(),
        )
        assertEquals(BlockCategory.ANALYTICS, category)
    }

    @Test
    fun shouldNotBlockWhenDisabled() {
        assertNull(
            TrackingBlocker.shouldBlock(
                "https://doubleclick.net/ad",
                "https://example.com/",
                enabled = false,
                allowedSites = emptySet(),
            ),
        )
    }

    @Test
    fun shouldNotBlockFirstPartyRequests() {
        assertNull(
            TrackingBlocker.shouldBlock(
                "https://hm.baidu.com/hm.js",
                "https://hm.baidu.com/page",
                enabled = true,
                allowedSites = emptySet(),
            ),
        )
    }

    @Test
    fun shouldNotBlockAllowedRequestHostOrPageHost() {
        assertNull(
            TrackingBlocker.shouldBlock(
                "https://doubleclick.net/ad",
                "https://example.com/",
                enabled = true,
                allowedSites = setOf("doubleclick.net"),
            ),
        )
        assertNull(
            TrackingBlocker.shouldBlock(
                "https://doubleclick.net/ad",
                "https://example.com/",
                enabled = true,
                allowedSites = setOf("example.com"),
            ),
        )
    }

    @Test
    fun shouldNotBlockUnknownOrNonHttpHosts() {
        assertNull(
            TrackingBlocker.shouldBlock(
                "https://cdn.example.com/app.js",
                "https://example.com/",
                enabled = true,
                allowedSites = emptySet(),
            ),
        )
        assertNull(
            TrackingBlocker.shouldBlock(
                "data:image/png;base64,xx",
                "https://example.com/",
                enabled = true,
                allowedSites = emptySet(),
            ),
        )
    }

    @Test
    fun shouldBlockWhenPageUrlMissing() {
        assertEquals(
            BlockCategory.ADVERTISING,
            TrackingBlocker.shouldBlock(
                "https://ad.doubleclick.net/x",
                pageUrl = null,
                enabled = true,
                allowedSites = emptySet(),
            ),
        )
    }

    @Test
    fun blockSummaryAccumulatesByCategory() {
        val summary = BlockSummary()
            .plus(BlockCategory.ADVERTISING)
            .plus(BlockCategory.ADVERTISING)
            .plus(BlockCategory.ANALYTICS)
        assertEquals(3, summary.count)
        assertEquals(2, summary.byCategory[BlockCategory.ADVERTISING])
        assertEquals(1, summary.byCategory[BlockCategory.ANALYTICS])
        assertNull(summary.byCategory[BlockCategory.SOCIAL])
        assertEquals(0, BlockSummary().count)
    }
}
