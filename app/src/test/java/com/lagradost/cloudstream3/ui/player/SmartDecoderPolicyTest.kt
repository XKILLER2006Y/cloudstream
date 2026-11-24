package com.lagradost.cloudstream3.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartDecoderPolicyTest {

    @Test
    fun `smart auto on phone starts HW-first with SW fallback then escalates to SW-preferred`() {
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(
                videoMode = SmartDecoderPolicy.EXT_ON,
                audioMode = SmartDecoderPolicy.EXT_ON,
            ),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, fallbackTier = 0)
        )
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(
                videoMode = SmartDecoderPolicy.EXT_PREFER,
                audioMode = SmartDecoderPolicy.EXT_PREFER,
            ),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, fallbackTier = 1)
        )
        assertEquals(1, SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, currentTier = 0))
        assertNull(SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, currentTier = 1))
    }

    @Test
    fun `smart auto on TV keeps HW video and enables enhanced SW audio with 2-step rescue`() {
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(
                videoMode = SmartDecoderPolicy.EXT_OFF,
                audioMode = SmartDecoderPolicy.EXT_ON,
            ),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, fallbackTier = 0)
        )
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(
                videoMode = SmartDecoderPolicy.EXT_ON,
                audioMode = SmartDecoderPolicy.EXT_ON,
            ),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, fallbackTier = 1)
        )
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(
                videoMode = SmartDecoderPolicy.EXT_PREFER,
                audioMode = SmartDecoderPolicy.EXT_PREFER,
            ),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, fallbackTier = 2)
        )
        assertEquals(1, SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, currentTier = 0))
        assertEquals(2, SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, currentTier = 1))
        assertNull(SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, currentTier = 2))
    }

    @Test
    fun `balanced and enhanced audio modes escalate cleanly and normalize legacy value 4`() {
        assertEquals(SmartDecoderPolicy.MODE_ENHANCED_AUDIO, SmartDecoderPolicy.normalizePrefValue(4))
        assertEquals(SmartDecoderPolicy.MODE_SMART_AUTO, SmartDecoderPolicy.normalizePrefValue(-1))

        assertEquals(
            SmartDecoderPolicy.DecoderConfig(SmartDecoderPolicy.EXT_ON, SmartDecoderPolicy.EXT_ON),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_BALANCED, isTvLayout = false, fallbackTier = 0)
        )
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(SmartDecoderPolicy.EXT_PREFER, SmartDecoderPolicy.EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_BALANCED, isTvLayout = false, fallbackTier = 1)
        )
        assertNull(SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_BALANCED, isTvLayout = false, currentTier = 1))

        assertEquals(
            SmartDecoderPolicy.DecoderConfig(SmartDecoderPolicy.EXT_OFF, SmartDecoderPolicy.EXT_ON),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_LEGACY_HW_PLUS_AUDIO_ON, isTvLayout = false, fallbackTier = 0)
        )
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(SmartDecoderPolicy.EXT_ON, SmartDecoderPolicy.EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_ENHANCED_AUDIO, isTvLayout = false, fallbackTier = 1)
        )
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(SmartDecoderPolicy.EXT_PREFER, SmartDecoderPolicy.EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_ENHANCED_AUDIO, isTvLayout = false, fallbackTier = 2)
        )
        assertNull(SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_ENHANCED_AUDIO, isTvLayout = false, currentTier = 2))
    }

    @Test
    fun `hardware only and maximum compatibility never auto escalate`() {
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(SmartDecoderPolicy.EXT_OFF, SmartDecoderPolicy.EXT_OFF),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_HARDWARE_ONLY, isTvLayout = false, fallbackTier = 2)
        )
        assertEquals(
            SmartDecoderPolicy.DecoderConfig(SmartDecoderPolicy.EXT_PREFER, SmartDecoderPolicy.EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_COMPATIBILITY_SW, isTvLayout = true, fallbackTier = 0)
        )
        assertNull(SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_HARDWARE_ONLY, isTvLayout = false, currentTier = 0))
        assertNull(SmartDecoderPolicy.nextFallbackTier(SmartDecoderPolicy.MODE_COMPATIBILITY_SW, isTvLayout = false, currentTier = 0))
    }

    @Test
    fun `isDecoderError detects media3 decoder error codes and nested causes only`() {
        for (code in 4001..4005) {
            assertTrue("Expected $code to be treated as decoder error", SmartDecoderPolicy.isDecoderError(code, null))
        }
        assertFalse(SmartDecoderPolicy.isDecoderError(2001, null))
        assertFalse(SmartDecoderPolicy.isDecoderError(1000, IllegalStateException("unrelated")))

        class DecoderInitializationException : Exception("init failed")
        class MediaCodecDecoderException : Exception("decode failed")

        assertTrue(SmartDecoderPolicy.isDecoderError(1000, RuntimeException(DecoderInitializationException())))
        assertTrue(SmartDecoderPolicy.isDecoderError(1000, MediaCodecDecoderException()))
    }
}
