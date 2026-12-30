package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SecurityTest {
    @Test
    fun httpsPolicyParsesKeysAndDefaultsToOff() {
        assertEquals(HttpsPolicy.OFF, HttpsPolicy.fromKey("off"))
        assertEquals(HttpsPolicy.PREFER, HttpsPolicy.fromKey("prefer"))
        assertEquals(HttpsPolicy.ONLY, HttpsPolicy.fromKey("only"))
        assertEquals(HttpsPolicy.OFF, HttpsPolicy.fromKey(null))
        assertEquals(HttpsPolicy.OFF, HttpsPolicy.fromKey("bogus"))
    }

    @Test
    fun sslProblemMapsAllAndroidCodes() {
        assertEquals(SslProblem.NOT_YET_VALID, SslProblem.fromCode(0))
        assertEquals(SslProblem.EXPIRED, SslProblem.fromCode(1))
        assertEquals(SslProblem.HOST_MISMATCH, SslProblem.fromCode(2))
        assertEquals(SslProblem.UNTRUSTED, SslProblem.fromCode(3))
        assertEquals(SslProblem.DATE_INVALID, SslProblem.fromCode(4))
        assertEquals(SslProblem.INVALID, SslProblem.fromCode(5))
        assertEquals(SslProblem.INVALID, SslProblem.fromCode(99))
    }

    @Test
    fun externalLinkRequiresBothHttpPagesAndDifferentHosts() {
        assertTrue(
            NavigationGuard.isExternalLink("https://a.example/x", "https://b.example/y"),
        )
        assertFalse(
            NavigationGuard.isExternalLink("https://a.example/x", "https://a.example/y"),
        )
        assertFalse(NavigationGuard.isExternalLink(null, "https://b.example/y"))
        assertFalse(NavigationGuard.isExternalLink("", "https://b.example/y"))
        assertFalse(
            NavigationGuard.isExternalLink("file:///android_asset/about.html", "https://b.example/"),
        )
        assertFalse(NavigationGuard.isExternalLink("https://a.example/", "data:text/plain,hi"))
    }

    @Test
    fun externalLinkComparesHostsCaseInsensitivelyAndIgnoresPort() {
        assertFalse(
            NavigationGuard.isExternalLink("https://A.example:8443/x", "https://a.example/y"),
        )
        // 子域名视为不同站点，仍算外链
        assertTrue(
            NavigationGuard.isExternalLink("https://a.example/x", "https://sub.a.example/y"),
        )
    }

    @Test
    fun upgradeToHttpsRewritesOnlyHttpPrefix() {
        assertEquals(
            "https://a.example/x?q=1",
            NavigationGuard.upgradeToHttps("http://a.example/x?q=1"),
        )
        assertEquals(
            "https://a.example/",
            NavigationGuard.upgradeToHttps("HTTP://a.example/"),
        )
        assertEquals(
            "https://a.example/",
            NavigationGuard.upgradeToHttps("https://a.example/"),
        )
        assertEquals("about:blank", NavigationGuard.upgradeToHttps("about:blank"))
        assertEquals(
            "file:///android_asset/about.html",
            NavigationGuard.upgradeToHttps("file:///android_asset/about.html"),
        )
    }
}
