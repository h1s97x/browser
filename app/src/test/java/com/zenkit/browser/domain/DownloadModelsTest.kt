package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DownloadModelsTest {

    @Test
    fun statusMapping() {
        assertEquals(DownloadStatus.PENDING, DownloadStatus.fromSystemStatus(1))
        assertEquals(DownloadStatus.RUNNING, DownloadStatus.fromSystemStatus(2))
        assertEquals(DownloadStatus.PAUSED, DownloadStatus.fromSystemStatus(4))
        assertEquals(DownloadStatus.SUCCESSFUL, DownloadStatus.fromSystemStatus(8))
        assertEquals(DownloadStatus.FAILED, DownloadStatus.fromSystemStatus(16))
        assertEquals(DownloadStatus.UNKNOWN, DownloadStatus.fromSystemStatus(99))
    }

    @Test
    fun progressOnlyForRunningWithKnownTotal() {
        val running = DownloadItem(1L, "a.bin", "https://a.com/a.bin", 2, 50, 200, null)
        assertEquals(0.25f, running.progress)
        assertEquals(1f, running.copy(bytesDownloaded = 500).progress)
        assertNull(running.copy(status = 8).progress)
        assertNull(running.copy(totalBytes = 0).progress)
        assertNull(running.copy(totalBytes = -1).progress)
    }

    @Test
    fun supportedDownloadUrls() {
        assertTrue(DownloadUrls.isSupported("https://example.com/a.zip"))
        assertTrue(DownloadUrls.isSupported(" HTTP://10.0.2.2:8000/file.txt "))
        assertFalse(DownloadUrls.isSupported("blob:https://example.com/123"))
        assertFalse(DownloadUrls.isSupported("data:text/plain;base64,SGVsbG8="))
        assertFalse(DownloadUrls.isSupported("javascript:void(0)"))
        assertFalse(DownloadUrls.isSupported(null))
        assertFalse(DownloadUrls.isSupported(""))
    }

    @Test
    fun statusZeroAndProgressEdges() {
        assertEquals(DownloadStatus.UNKNOWN, DownloadStatus.fromSystemStatus(0))
        assertEquals(DownloadStatus.PENDING, DownloadStatus.fromSystemStatus(1))
        assertEquals(DownloadStatus.RUNNING, DownloadStatus.fromSystemStatus(2))
        assertEquals(DownloadStatus.PAUSED, DownloadStatus.fromSystemStatus(4))
        assertEquals(DownloadStatus.SUCCESSFUL, DownloadStatus.fromSystemStatus(8))
        assertEquals(DownloadStatus.FAILED, DownloadStatus.fromSystemStatus(16))
        val item = DownloadItem(1L, "a.bin", "https://a.com/a.bin", 2, 0, 100, null)
        assertEquals(0f, item.progress)
        assertEquals(0f, item.copy(bytesDownloaded = -5).progress)
        assertEquals(1f, item.copy(bytesDownloaded = 100).progress)
        assertEquals(0.5f, item.copy(bytesDownloaded = 50).progress)
        assertNull(item.copy(status = 4).progress)
        assertNull(item.copy(totalBytes = 0).progress)
        assertFalse(DownloadUrls.isSupported("ftp://example.com/a.zip"))
        assertFalse(DownloadUrls.isSupported("http:/example.com"))
    }
}
