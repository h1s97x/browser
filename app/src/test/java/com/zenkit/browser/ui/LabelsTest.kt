package com.zenkit.browser.ui

import com.zenkit.browser.domain.BrowserFontSize
import com.zenkit.browser.domain.DownloadStatus
import com.zenkit.browser.domain.SearchEngine
import com.zenkit.browser.domain.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LabelsTest {

    @Test
    fun everyEnumValueMapsToDistinctLabel() {
        assertTrue(ThemeMode.entries.map { it.labelRes() }.all { it != 0 })
        assertEquals(ThemeMode.entries.size, ThemeMode.entries.map { it.labelRes() }.toSet().size)
        assertEquals(SearchEngine.entries.size, SearchEngine.entries.map { it.labelRes() }.toSet().size)
        assertEquals(BrowserFontSize.entries.size, BrowserFontSize.entries.map { it.labelRes() }.toSet().size)
        assertEquals(DownloadStatus.entries.size, DownloadStatus.entries.map { it.labelRes() }.toSet().size)
    }

    @Test
    fun formatBytesScalesUnits() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("0 B", formatBytes(-5))
        assertEquals("1 B", formatBytes(1))
        assertEquals("1023 B", formatBytes(1023))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.5 KB", formatBytes(1536))
        assertEquals("1.0 MB", formatBytes(1024L * 1024))
        assertEquals("1.00 GB", formatBytes(1024L * 1024 * 1024))
    }
}
