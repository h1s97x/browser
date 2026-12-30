package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PagePermissionTest {

    @Test
    fun videoAndAudioMapToCameraAndMicrophone() {
        val decision = PagePermissions.classify(
            listOf(PagePermissions.RESOURCE_VIDEO_CAPTURE, PagePermissions.RESOURCE_AUDIO_CAPTURE),
        )
        assertEquals(
            PagePermissionDecision.Prompt(listOf(PagePermissionType.CAMERA, PagePermissionType.MICROPHONE)),
            decision,
        )
    }

    @Test
    fun singleCaptureTypeAndDuplicatesAreNormalized() {
        assertEquals(
            PagePermissionDecision.Prompt(listOf(PagePermissionType.CAMERA)),
            PagePermissions.classify(
                listOf(PagePermissions.RESOURCE_VIDEO_CAPTURE, PagePermissions.RESOURCE_VIDEO_CAPTURE),
            ),
        )
        assertEquals(
            PagePermissionDecision.Prompt(listOf(PagePermissionType.MICROPHONE)),
            PagePermissions.classify(listOf(" " + PagePermissions.RESOURCE_AUDIO_CAPTURE + " ")),
        )
    }

    @Test
    fun protectedMediaOnlyAutoAllowsButMixedWithCapturePrompts() {
        assertEquals(
            PagePermissionDecision.AutoAllow,
            PagePermissions.classify(listOf(PagePermissions.RESOURCE_PROTECTED_MEDIA_ID)),
        )
        assertIs<PagePermissionDecision.Prompt>(
            PagePermissions.classify(
                listOf(PagePermissions.RESOURCE_PROTECTED_MEDIA_ID, PagePermissions.RESOURCE_VIDEO_CAPTURE),
            ),
        )
    }

    @Test
    fun unsupportedOrEmptyResourcesAutoDeny() {
        assertEquals(PagePermissionDecision.AutoDeny, PagePermissions.classify(emptyList()))
        assertEquals(PagePermissionDecision.AutoDeny, PagePermissions.classify(listOf("  ")))
        assertEquals(
            PagePermissionDecision.AutoDeny,
            PagePermissions.classify(listOf(PagePermissions.RESOURCE_MIDI_SYSEX)),
        )
        assertEquals(
            PagePermissionDecision.AutoDeny,
            PagePermissions.classify(
                listOf(PagePermissions.RESOURCE_MIDI_SYSEX, PagePermissions.RESOURCE_PROTECTED_MEDIA_ID),
            ),
        )
    }

    @Test
    fun originLabelNormalizesOrigin() {
        assertEquals("https://example.com", PagePermissions.originLabel("https://Example.com:443/path?q=1"))
        assertEquals("http://10.0.2.2:8000", PagePermissions.originLabel("http://10.0.2.2:8000/"))
        assertEquals("file:///android_asset/about.html", PagePermissions.originLabel("file:///android_asset/about.html"))
        assertEquals("", PagePermissions.originLabel(""))
    }
}
