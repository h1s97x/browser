package com.zenkit.browser.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrowserMotionTest {

    @Test
    fun motionTokensKeepTheDocumentedDurationLadderAndStaggerSteps() {
        assertEquals(150, BrowserMotion.FAST_MS)
        assertEquals(260, BrowserMotion.MEDIUM_MS)
        assertEquals(420, BrowserMotion.SLOW_MS)
        assertEquals(520, BrowserMotion.EMPHASIZED_MS)
        assertEquals(26, BrowserMotion.STAGGER_STEP_MS)
        assertEquals(8, BrowserMotion.STAGGER_MAX_INDEX)
        assertTrue(BrowserMotion.FAST_MS < BrowserMotion.MEDIUM_MS)
        assertTrue(BrowserMotion.MEDIUM_MS < BrowserMotion.SLOW_MS)
        assertTrue(BrowserMotion.SLOW_MS < BrowserMotion.EMPHASIZED_MS)
    }

    @Test
    fun staggerDelayClampsIndexIntoTheVisibleWindow() {
        assertEquals(0, BrowserMotion.staggerDelayMs(-3))
        assertEquals(0, BrowserMotion.staggerDelayMs(0))
        assertEquals(78, BrowserMotion.staggerDelayMs(3))
        assertEquals(26 * BrowserMotion.STAGGER_MAX_INDEX, BrowserMotion.staggerDelayMs(BrowserMotion.STAGGER_MAX_INDEX))
        assertEquals(26 * BrowserMotion.STAGGER_MAX_INDEX, BrowserMotion.staggerDelayMs(99))
    }

    @Test
    fun springPresetsExposeConfiguredDampingAndStiffness() {
        val defaultSpatial: SpringSpec<Float> = BrowserMotion.spatialSpring()
        assertEquals(0.78f, defaultSpatial.dampingRatio)
        assertEquals(420f, defaultSpatial.stiffness)

        val custom: SpringSpec<Float> = BrowserMotion.spatialSpring(dampingRatio = 0.9f, stiffness = 200f)
        assertEquals(0.9f, custom.dampingRatio)
        assertEquals(200f, custom.stiffness)

        val bouncy: SpringSpec<Float> = BrowserMotion.bouncySpring
        assertEquals(Spring.DampingRatioMediumBouncy, bouncy.dampingRatio)
        assertEquals(Spring.StiffnessMediumLow, bouncy.stiffness)
    }
}
