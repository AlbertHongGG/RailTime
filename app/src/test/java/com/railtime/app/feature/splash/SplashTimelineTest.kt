package com.railtime.app.feature.splash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashTimelineTest {

    @Test
    fun `start frame hides logo and text at initial scale and offset`() {
        val start = SplashTimeline.evaluate(0f)
        assertEquals(0f, start.logoAlpha, 1e-4f)
        assertEquals(0.9f, start.logoScale, 1e-4f)
        assertEquals(0f, start.textAlpha, 1e-4f)
        assertEquals(-24f, start.textSlideOffsetDp, 1e-4f)
    }

    @Test
    fun `mid frame completes logo fade and begins text unfold`() {
        val mid = SplashTimeline.evaluate(0.5f)
        assertEquals(1f, mid.logoAlpha, 1e-4f)
        assertEquals(1f, mid.logoScale, 1e-4f)
        assertEquals(0f, mid.textAlpha, 1e-4f)
        assertTrue(mid.textSlideOffsetDp > -24f && mid.textSlideOffsetDp < 0f)
    }

    @Test
    fun `end frame settles all properties cleanly and clamps out-of-range input`() {
        val settled = SplashTimeline.evaluate(0.9f)
        assertEquals(1f, settled.logoAlpha, 1e-4f)
        assertEquals(1f, settled.logoScale, 1e-4f)
        assertEquals(1f, settled.textAlpha, 1e-4f)
        assertEquals(0f, settled.textSlideOffsetDp, 1e-4f)

        val clamped = SplashTimeline.evaluate(1.5f)
        assertEquals(settled, clamped)
    }
}
