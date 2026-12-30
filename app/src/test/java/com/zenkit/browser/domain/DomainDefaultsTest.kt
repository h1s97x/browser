package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DomainDefaultsTest {

    @Test
    fun unknownKeysFallBackToDefaults() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("nope"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
        assertEquals(SearchEngine.BAIDU, SearchEngine.fromKey(null))
        assertEquals(SearchEngine.BAIDU, SearchEngine.fromKey("nope"))
        assertEquals(SearchEngine.GOOGLE, SearchEngine.fromKey("google"))
        assertEquals(BrowserFontSize.NORMAL, BrowserFontSize.fromPercent(0))
        assertEquals(BrowserFontSize.LARGE, BrowserFontSize.fromPercent(115))
    }

    @Test
    fun searchEngineBuildsEncodedUrl() {
        assertEquals("https://www.baidu.com/s?wd=%E4%BD%A0%E5%A5%BD", SearchEngine.BAIDU.buildQueryUrl(" 你好 "))
        assertEquals("https://cn.bing.com/search?q=a+b", SearchEngine.BING.buildQueryUrl("a b"))
        assertTrue(SearchEngine.entries.all { it.queryTemplate.contains("%s") })
    }

    @Test
    fun defaultShortcutsAreWellFormed() {
        val items = DefaultShortcuts.items
        assertTrue(items.size >= 6)
        assertEquals(items.size, items.map { it.id }.toSet().size)
        assertTrue(items.all { it.title.isNotBlank() && it.url.startsWith("https://") })
    }

    @Test
    fun fontScaleDefaultsAreSensible() {
        assertEquals(100, BrowserFontSize.NORMAL.percent)
        assertEquals(BrowserFontSize.entries.size, BrowserFontSize.entries.map { it.percent }.toSet().size)
        assertFalse(BrowserFontSize.entries.any { it.percent < 50 || it.percent > 200 })
    }

    @Test
    fun allEnumKeysRoundTrip() {
        assertEquals(ThemeMode.entries.size, ThemeMode.entries.map { it.key }.toSet().size)
        for (mode in ThemeMode.entries) assertEquals(mode, ThemeMode.fromKey(mode.key))
        assertEquals(SearchEngine.entries.size, SearchEngine.entries.map { it.key }.toSet().size)
        for (engine in SearchEngine.entries) assertEquals(engine, SearchEngine.fromKey(engine.key))
        for (size in BrowserFontSize.entries) assertEquals(size, BrowserFontSize.fromPercent(size.percent))
        assertEquals(ReaderBackground.entries.size, ReaderBackground.entries.map { it.key }.toSet().size)
        for (background in ReaderBackground.entries) assertEquals(background, ReaderBackground.fromKey(background.key))
        assertEquals(ReaderBackground.LIGHT, ReaderBackground.fromKey(null))
        assertEquals(ReaderBackground.LIGHT, ReaderBackground.fromKey("nope"))
        assertEquals(ReaderLineSpacing.entries.size, ReaderLineSpacing.entries.map { it.key }.toSet().size)
        for (spacing in ReaderLineSpacing.entries) assertEquals(spacing, ReaderLineSpacing.fromKey(spacing.key))
        assertEquals(ReaderLineSpacing.NORMAL, ReaderLineSpacing.fromKey(null))
        assertEquals(ReaderLineSpacing.NORMAL, ReaderLineSpacing.fromKey("nope"))
    }
}
