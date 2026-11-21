package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.utils.GlassHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassTest {

    @Test
    fun isLiquidGlassEnabled_nullContext_defaultsToTrue() {
        val enabled = GlassHelper.isLiquidGlassEnabled(null)
        assertTrue(enabled)
    }

    @Test
    fun calculateBlurProgress_zeroScroll_returnsZero() {
        val radius = GlassHelper.calculateBlurProgress(0, maxScroll = 400, maxRadius = 24f)
        assertEquals(0f, radius, 0.001f)
    }

    @Test
    fun calculateBlurProgress_halfScroll_returnsHalfRadius() {
        val radius = GlassHelper.calculateBlurProgress(200, maxScroll = 400, maxRadius = 24f)
        assertEquals(12f, radius, 0.001f)
    }

    @Test
    fun calculateBlurProgress_maxScroll_clampsToMaxRadius() {
        val radius = GlassHelper.calculateBlurProgress(400, maxScroll = 400, maxRadius = 24f)
        assertEquals(24f, radius, 0.001f)

        // Overscroll must remain clamped to 24f
        val overscrollRadius = GlassHelper.calculateBlurProgress(1000, maxScroll = 400, maxRadius = 24f)
        assertEquals(24f, overscrollRadius, 0.001f)
    }

    @Test
    fun calculateBlurProgress_negativeScroll_clampsToZero() {
        val radius = GlassHelper.calculateBlurProgress(-50, maxScroll = 400, maxRadius = 24f)
        assertEquals(0f, radius, 0.001f)
    }

    @Test
    fun calculateBlurProgress_zeroMaxScroll_doesNotDivideByZero() {
        val radius = GlassHelper.calculateBlurProgress(100, maxScroll = 0, maxRadius = 24f)
        // Coerced to at least 1, so 100 / 1 -> clamped to 1f -> 24f
        assertEquals(24f, radius, 0.001f)
    }

    @Test
    fun applyPosterScrollBlur_nullView_handlesSafelyWithoutException() {
        GlassHelper.applyPosterScrollBlur(null, 100)
    }

    @Test
    fun applyAmbientAuroraGlow_nullInputs_handlesSafelyWithoutException() {
        GlassHelper.applyAmbientAuroraGlow(null, null)
    }

    @Test
    fun applyTvFocusState_nullView_handlesSafelyWithoutException() {
        GlassHelper.applyTvFocusState(null, true)
    }

    @Test
    fun applyDialogBackdropBlur_nullInputs_handlesSafelyWithoutException() {
        GlassHelper.applyDialogBackdropBlur(null)
        GlassHelper.applyWindowBlur(null)
    }
}
