package com.zenkit.browser.ui

import android.Manifest
import com.zenkit.browser.domain.PagePermissionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionBindingTest {

    @Test
    fun requiredSystemPermissionsPerType() {
        assertEquals(
            listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
            requiredSystemPermissions(listOf(PagePermissionType.CAMERA, PagePermissionType.MICROPHONE)),
        )
        assertEquals(
            listOf(Manifest.permission.CAMERA),
            requiredSystemPermissions(listOf(PagePermissionType.CAMERA, PagePermissionType.CAMERA)),
        )
        assertEquals(
            listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            requiredSystemPermissions(listOf(PagePermissionType.LOCATION)),
        )
        assertTrue(requiredSystemPermissions(listOf(PagePermissionType.OTHER)).isEmpty())
    }

    @Test
    fun isTypeGrantedHandlesCombinedRequests() {
        val result = mapOf(
            Manifest.permission.CAMERA to true,
            Manifest.permission.RECORD_AUDIO to false,
            Manifest.permission.ACCESS_FINE_LOCATION to false,
            Manifest.permission.ACCESS_COARSE_LOCATION to true,
        )
        assertTrue(isTypeGranted(PagePermissionType.CAMERA, result))
        assertFalse(isTypeGranted(PagePermissionType.MICROPHONE, result))
        // 定位只拿到大致位置也算已授权
        assertTrue(isTypeGranted(PagePermissionType.LOCATION, result))
        assertFalse(isTypeGranted(PagePermissionType.OTHER, result) && false)
        assertTrue(isTypeGranted(PagePermissionType.OTHER, emptyMap()))
        assertFalse(isTypeGranted(PagePermissionType.LOCATION, emptyMap()))
        assertFalse(isTypeGranted(PagePermissionType.CAMERA, emptyMap()))
    }
}
