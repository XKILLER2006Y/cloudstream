package com.lagradost.cloudstream3.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoFrameRateHelperTest {

    @Test
    fun cinema_24p_on_50_60hz_never_selects_50hz() {
        val chosen = AutoFrameRateHelper.selectBestRefreshRate(23.976f, listOf(50f, 60f))
        assertNull("23.976fps must never switch down to 50Hz", chosen)
    }

    @Test
    fun cinema_24p_prefers_exact_or_highest_clean_multiple() {
        val exact = AutoFrameRateHelper.selectBestRefreshRate(23.976f, listOf(23.976f, 50f, 60f, 120f))
        assertEquals(23.976f, exact!!, 0.01f)

        val multiple120 = AutoFrameRateHelper.selectBestRefreshRate(24.0f, listOf(50f, 60f, 120f))
        assertEquals(120f, multiple120!!, 0.01f)
    }

    @Test
    fun ntsc_29_97_prefers_59_94_or_60_over_30hz() {
        val chosen = AutoFrameRateHelper.selectBestRefreshRate(29.97f, listOf(30f, 50f, 59.94f, 60f))
        assertEquals(59.94f, chosen!!, 0.05f)
    }

    @Test
    fun pal_25p_selects_50hz_multiple() {
        val chosen = AutoFrameRateHelper.selectBestRefreshRate(25.0f, listOf(50f, 60f))
        assertEquals(50f, chosen!!, 0.05f)
    }
}
