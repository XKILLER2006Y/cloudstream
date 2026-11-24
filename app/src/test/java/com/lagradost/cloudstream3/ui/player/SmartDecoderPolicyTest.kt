package com.lagradost.cloudstream3.ui.player

import com.lagradost.cloudstream3.ui.player.SmartDecoderPolicy.DecoderConfig
import com.lagradost.cloudstream3.ui.player.SmartDecoderPolicy.EXT_OFF
import com.lagradost.cloudstream3.ui.player.SmartDecoderPolicy.EXT_ON
import com.lagradost.cloudstream3.ui.player.SmartDecoderPolicy.EXT_PREFER
import com.lagradost.cloudstream3.ui.player.SmartDecoderPolicy.FailedTrack
import com.lagradost.cloudstream3.ui.player.SmartDecoderPolicy.FallbackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartDecoderPolicyTest {

    @Test
    fun `audio-only failure escalates audio to PREFER while keeping hardware video intact`() {
        val tier0 = FallbackState()
        assertEquals(
            DecoderConfig(videoMode = EXT_ON, audioMode = EXT_ON),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, state = tier0)
        )

        val audioEsc = SmartDecoderPolicy.nextFallbackState(
            prefValue = SmartDecoderPolicy.MODE_SMART_AUTO,
            isTvLayout = false,
            current = tier0,
            failedTrack = FailedTrack.AUDIO,
        )!!
        assertEquals(FallbackState(videoTier = 0, audioTier = 1), audioEsc)
        assertEquals(
            DecoderConfig(videoMode = EXT_ON, audioMode = EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, state = audioEsc)
        )

        // Second audio failure must cap cleanly (no infinite reload loop)
        assertNull(
            SmartDecoderPolicy.nextFallbackState(
                prefValue = SmartDecoderPolicy.MODE_SMART_AUTO,
                isTvLayout = false,
                current = audioEsc,
                failedTrack = FailedTrack.AUDIO,
            )
        )

        // Subsequent video failure escalates video without breaking audio PREFER
        val bothEsc = SmartDecoderPolicy.nextFallbackState(
            prefValue = SmartDecoderPolicy.MODE_SMART_AUTO,
            isTvLayout = false,
            current = audioEsc,
            failedTrack = FailedTrack.VIDEO,
        )!!
        assertEquals(
            DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, state = bothEsc)
        )
        assertNull(
            SmartDecoderPolicy.nextFallbackState(
                prefValue = SmartDecoderPolicy.MODE_SMART_AUTO,
                isTvLayout = false,
                current = bothEsc,
                failedTrack = FailedTrack.UNKNOWN,
            )
        )
    }

    @Test
    fun `video-only failure escalates video independently without forcing audio to software`() {
        val tier0 = FallbackState()
        val videoEsc = SmartDecoderPolicy.nextFallbackState(
            prefValue = SmartDecoderPolicy.MODE_SMART_AUTO,
            isTvLayout = false,
            current = tier0,
            failedTrack = FailedTrack.VIDEO,
        )!!
        assertEquals(FallbackState(videoTier = 1, audioTier = 0), videoEsc)
        assertEquals(
            DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_ON),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = false, state = videoEsc)
        )
    }

    @Test
    fun `smart auto on TV isolates video and audio escalation paths cleanly`() {
        val s0 = FallbackState()
        assertEquals(
            DecoderConfig(videoMode = EXT_OFF, audioMode = EXT_ON),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, state = s0)
        )

        // Video failure on TV: (OFF, ON) -> (ON, ON) -> (PREFER, ON) -> null, keeping audioMode = EXT_ON
        val v1 = SmartDecoderPolicy.nextFallbackState(
            SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, current = s0, failedTrack = FailedTrack.VIDEO
        )!!
        assertEquals(DecoderConfig(videoMode = EXT_ON, audioMode = EXT_ON),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, state = v1))

        val v2 = SmartDecoderPolicy.nextFallbackState(
            SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, current = v1, failedTrack = FailedTrack.VIDEO
        )!!
        assertEquals(DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_ON),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, state = v2))

        assertNull(
            SmartDecoderPolicy.nextFallbackState(
                SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, current = v2, failedTrack = FailedTrack.VIDEO
            )
        )

        // Audio failure on TV: (OFF, ON) -> (OFF, PREFER) -> null, keeping HW video OFF
        val a1 = SmartDecoderPolicy.nextFallbackState(
            SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, current = s0, failedTrack = FailedTrack.AUDIO
        )!!
        assertEquals(DecoderConfig(videoMode = EXT_OFF, audioMode = EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, state = a1))
        assertNull(
            SmartDecoderPolicy.nextFallbackState(
                SmartDecoderPolicy.MODE_SMART_AUTO, isTvLayout = true, current = a1, failedTrack = FailedTrack.AUDIO
            )
        )
    }

    @Test
    fun `drm streams hardware only and maximum compatibility never auto escalate`() {
        assertNull(
            SmartDecoderPolicy.nextFallbackState(
                prefValue = SmartDecoderPolicy.MODE_SMART_AUTO,
                isTvLayout = false,
                current = FallbackState(),
                failedTrack = FailedTrack.VIDEO,
                isDrm = true,
            )
        )
        assertNull(
            SmartDecoderPolicy.nextFallbackState(
                prefValue = SmartDecoderPolicy.MODE_HARDWARE_ONLY,
                isTvLayout = false,
                current = FallbackState(),
                failedTrack = FailedTrack.UNKNOWN,
            )
        )
        assertNull(
            SmartDecoderPolicy.nextFallbackState(
                prefValue = SmartDecoderPolicy.MODE_COMPATIBILITY_SW,
                isTvLayout = true,
                current = FallbackState(),
                failedTrack = FailedTrack.UNKNOWN,
            )
        )
        assertEquals(
            DecoderConfig(EXT_OFF, EXT_OFF),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_HARDWARE_ONLY, isTvLayout = false, state = FallbackState(2, 2))
        )
        assertEquals(
            DecoderConfig(EXT_PREFER, EXT_PREFER),
            SmartDecoderPolicy.resolve(SmartDecoderPolicy.MODE_COMPATIBILITY_SW, isTvLayout = true, state = FallbackState())
        )
    }

    @Test
    fun `legacy preferences normalize into deduplicated 4-option values`() {
        assertEquals(SmartDecoderPolicy.MODE_SMART_AUTO, SmartDecoderPolicy.normalizePrefValue(-1))
        assertEquals(SmartDecoderPolicy.MODE_SMART_AUTO, SmartDecoderPolicy.normalizePrefValue(0))
        assertEquals(SmartDecoderPolicy.MODE_SMART_AUTO, SmartDecoderPolicy.normalizePrefValue(99))
        assertEquals(SmartDecoderPolicy.MODE_ENHANCED_AUDIO, SmartDecoderPolicy.normalizePrefValue(3))
        assertEquals(SmartDecoderPolicy.MODE_ENHANCED_AUDIO, SmartDecoderPolicy.normalizePrefValue(4))
        assertEquals(SmartDecoderPolicy.MODE_COMPATIBILITY_SW, SmartDecoderPolicy.normalizePrefValue(2))
        assertEquals(SmartDecoderPolicy.MODE_HARDWARE_ONLY, SmartDecoderPolicy.normalizePrefValue(1))
    }

    @Test
    fun `classifyFailedTrack and isDecoderError accurately inspect mime types codes and causes`() {
        assertEquals(FailedTrack.VIDEO, SmartDecoderPolicy.classifyFailedTrack("video/hevc", null))
        assertEquals(FailedTrack.AUDIO, SmartDecoderPolicy.classifyFailedTrack("audio/eac3", null))

        class MediaCodecAudioRendererException(msg: String) : Exception(msg)
        class MediaCodecVideoRendererException(msg: String) : Exception(msg)

        assertEquals(
            FailedTrack.AUDIO,
            SmartDecoderPolicy.classifyFailedTrack(null, MediaCodecAudioRendererException("AudioSink failed"))
        )
        assertEquals(
            FailedTrack.VIDEO,
            SmartDecoderPolicy.classifyFailedTrack(null, MediaCodecVideoRendererException("video/avc failed"))
        )
        assertEquals(
            FailedTrack.UNKNOWN,
            SmartDecoderPolicy.classifyFailedTrack(null, IllegalStateException("generic"))
        )

        for (code in 4001..4005) {
            assertTrue("Expected $code to be decoder error", SmartDecoderPolicy.isDecoderError(code, null))
        }
        assertFalse(SmartDecoderPolicy.isDecoderError(2001, null))

        class DecoderInitializationException : Exception("init failed")
        class MediaCodecDecoderException : Exception("decode failed")
        assertTrue(SmartDecoderPolicy.isDecoderError(1000, RuntimeException(DecoderInitializationException())))
        assertTrue(SmartDecoderPolicy.isDecoderError(1000, MediaCodecDecoderException()))
    }
}
