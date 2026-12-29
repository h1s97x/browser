package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class UploadMimeTypesTest {

    @Test
    fun emptyOrWildcardFallsBackToAny() {
        assertEquals("*/*" to emptyList(), UploadMimeTypes.resolve(null))
        assertEquals("*/*" to emptyList(), UploadMimeTypes.resolve(emptyList()))
        assertEquals("*/*" to emptyList(), UploadMimeTypes.resolve(listOf("*/*")))
        assertEquals("*/*" to emptyList(), UploadMimeTypes.resolve(listOf("image/png", "*/*")))
    }

    @Test
    fun singleMimeUsesDirectType() {
        assertEquals("image/png" to emptyList(), UploadMimeTypes.resolve(listOf("IMAGE/PNG")))
        assertEquals("image/*" to emptyList(), UploadMimeTypes.resolve(listOf("image/*")))
    }

    @Test
    fun multipleMimesUseWildcardWithExtraTypes() {
        assertEquals(
            "*/*" to listOf("image/png", "application/pdf"),
            UploadMimeTypes.resolve(listOf("image/png", " application/pdf ", "image/png")),
        )
    }

    @Test
    fun extensionsMapToMimeTypes() {
        assertEquals("application/pdf" to emptyList(), UploadMimeTypes.resolve(listOf(".pdf")))
        assertEquals(
            "*/*" to listOf("image/jpeg", "text/plain"),
            UploadMimeTypes.resolve(listOf(".jpg", ".txt", "JPEG")),
        )
    }

    @Test
    fun unknownExtensionsFallBackToAny() {
        assertEquals("*/*" to emptyList(), UploadMimeTypes.resolve(listOf(".unknown", "qwerty")))
    }

    @Test
    fun duplicateMimeAndExtensionCollapseToSingleType() {
        assertEquals("image/png" to emptyList(), UploadMimeTypes.resolve(listOf("image/png", ".PNG")))
        assertEquals("application/pdf" to emptyList(), UploadMimeTypes.resolve(listOf("  ", ".pdf", "qwerty")))
        assertEquals("*/*" to emptyList(), UploadMimeTypes.resolve(listOf(".", "file.png", "   ")))
    }

    @Test
    fun wildcardSubtypeAloneIsKeptAsIs() {
        assertEquals("image/*" to emptyList(), UploadMimeTypes.resolve(listOf(" image/* ")))
        assertEquals(
            "*/*" to listOf("video/mp4", "audio/mpeg"),
            UploadMimeTypes.resolve(listOf(".mp4", ".mp3")),
        )
    }
}
