package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InlineDownloadsTest {

    @Test
    fun downloadUrlKindClassifiesSchemes() {
        assertEquals(DownloadUrlKind.HTTP, DownloadUrls.kind("https://a.com/x"))
        assertEquals(DownloadUrlKind.HTTP, DownloadUrls.kind(" HTTP://a.com/x "))
        assertEquals(DownloadUrlKind.DATA, DownloadUrls.kind("data:text/plain;base64,SGVsbG8="))
        assertEquals(DownloadUrlKind.BLOB, DownloadUrls.kind("blob:https://example.com/123"))
        assertEquals(DownloadUrlKind.UNSUPPORTED, DownloadUrls.kind("ftp://a.com/x"))
        assertEquals(DownloadUrlKind.UNSUPPORTED, DownloadUrls.kind(""))
        assertEquals(DownloadUrlKind.UNSUPPORTED, DownloadUrls.kind(null))
        assertTrue(DownloadUrls.isSupported("https://a.com/x"))
        assertTrue(!DownloadUrls.isSupported("data:,x"))
    }

    @Test
    fun parseBase64DataUrl() {
        val result = DataUrlParser.parse("data:text/plain;base64,SGVsbG8gV29ybGQ=")
        val ok = assertIs<DataUrlParser.Result.Ok>(result)
        assertEquals("text/plain", ok.download.mimeType)
        assertEquals("download.txt", ok.download.fileName)
        assertContentEquals("Hello World".toByteArray(), ok.download.bytes)
    }

    @Test
    fun parsePercentEncodedDataUrlAndDefaultMime() {
        val result = DataUrlParser.parse("data:,a%20b%2Bc%3D%E4%B8%AD")
        val ok = assertIs<DataUrlParser.Result.Ok>(result)
        assertEquals("text/plain", ok.download.mimeType)
        assertContentEquals("a b+c=中".toByteArray(Charsets.UTF_8), ok.download.bytes)
    }

    @Test
    fun parseDataUrlUsesContentDispositionAndFallbackMime() {
        val withName = DataUrlParser.parse(
            "data:image/png;base64,iVBORw0KGgo=",
            contentDisposition = "attachment; filename=\"photo.bin\"",
        )
        val ok = assertIs<DataUrlParser.Result.Ok>(withName)
        assertEquals("photo.bin", ok.download.fileName)
        assertEquals("image/png", ok.download.mimeType)

        val extended = DataUrlParser.parse(
            "data:application/json,%7B%7D",
            contentDisposition = "attachment; filename*=UTF-8''%E6%95%B0%E6%8D%AE.json",
        )
        val okExtended = assertIs<DataUrlParser.Result.Ok>(extended)
        assertEquals("数据.json", okExtended.download.fileName)
        assertEquals("application/json", okExtended.download.mimeType)
        assertContentEquals("{}".toByteArray(), okExtended.download.bytes)

        val fallback = DataUrlParser.parse("data:;base64,QQ==", fallbackMimeType = "application/zip")
        val okFallback = assertIs<DataUrlParser.Result.Ok>(fallback)
        assertEquals("application/zip", okFallback.download.mimeType)
        assertEquals("download.zip", okFallback.download.fileName)
    }

    @Test
    fun parseDataUrlRejectsInvalidAndOversized() {
        assertIs<DataUrlParser.Result.Error>(DataUrlParser.parse("https://a.com/x"))
        assertIs<DataUrlParser.Result.Error>(DataUrlParser.parse("data:text/plain;base64"))
        assertIs<DataUrlParser.Result.Error>(DataUrlParser.parse("data:text/plain;base64,@@@"))
        val tooLarge = DataUrlParser.parse("data:text/plain;base64,SGVsbG8gV29ybGQ=", maxBytes = 4)
        assertEquals(InlineDownloads.TOO_LARGE_MESSAGE, assertIs<DataUrlParser.Result.Error>(tooLarge).message)
        val tooLargeRaw = DataUrlParser.parse("data:,abcdef", maxBytes = 3)
        assertEquals(InlineDownloads.TOO_LARGE_MESSAGE, assertIs<DataUrlParser.Result.Error>(tooLargeRaw).message)
    }

    @Test
    fun fileNamesSanitizeAndGuess() {
        assertNull(InlineDownloads.sanitizeFileName(null))
        assertNull(InlineDownloads.sanitizeFileName("   "))
        assertNull(InlineDownloads.sanitizeFileName(".."))
        assertEquals("passwd", InlineDownloads.sanitizeFileName("../../etc/passwd"))
        assertEquals("a.txt", InlineDownloads.sanitizeFileName("C:\\temp\\a.txt"))
        assertEquals("x".repeat(80), InlineDownloads.sanitizeFileName("x".repeat(120)))
        assertEquals(
            "plain.txt",
            InlineDownloads.parseContentDispositionFileName("attachment; filename=plain.txt"),
        )
        assertNull(InlineDownloads.parseContentDispositionFileName("attachment"))
        assertEquals("download.bin", InlineDownloads.guessFileName(null, "application/unknown"))
        assertEquals("download.jpg", InlineDownloads.guessFileName(null, "image/jpeg"))
        assertEquals("download.txt", InlineDownloads.guessFileName(null, "text/plain; charset=utf-8"))
        assertEquals("job.pdf", InlineDownloads.guessFileName("attachment; filename=\"job.pdf\"", "application/pdf"))
        assertEquals("application/octet-stream", InlineDownloads.normalizeMime("  ", "application/octet-stream"))
        assertEquals("text/plain", InlineDownloads.normalizeMime("TEXT/PLAIN; charset=utf-8"))
    }

    @Test
    fun percentDecodeKeepsPlusAndMalformedEscapes() {
        assertContentEquals("a+b".toByteArray(), InlineDownloads.percentDecode("a+b"))
        assertContentEquals("%zz%2".toByteArray(), InlineDownloads.percentDecode("%zz%2"))
        assertContentEquals(byteArrayOf(0x00, 0xff.toByte()), InlineDownloads.percentDecode("%00%ff"))
    }
}
