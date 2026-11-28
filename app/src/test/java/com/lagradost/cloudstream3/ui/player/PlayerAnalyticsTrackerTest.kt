package com.lagradost.cloudstream3.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerAnalyticsTrackerTest {

    @Test
    fun buildStats_prefersExplicitDecoderNamesAndComputesResolutionAndHeadway() {
        val info = PlayerAnalyticsTracker.buildStats(
            videoWidth = 1920,
            videoHeight = 1080,
            videoBitrate = 5_000_000,
            videoCodecs = "avc1.640028",
            videoMimeType = "video/avc",
            audioCodecs = "mp4a.40.2",
            audioMimeType = "audio/mp4a-latm",
            videoFps = 23.976f,
            currentPositionMs = 10_000L,
            bufferedPositionMs = 24_500L,
            playbackSpeed = 1.25f,
            lastVideoDecoderName = "c2.android.avc.decoder",
            lastAudioDecoderName = "c2.android.aac.decoder",
            droppedFrames = 3,
            lastBandwidthEstimate = 8_000_000L,
        )

        assertEquals("c2.android.avc.decoder", info.videoDecoder)
        assertEquals("c2.android.aac.decoder", info.audioDecoder)
        assertEquals("1920x1080", info.resolution)
        assertEquals("5000 kbps", info.bitrate)
        assertNotNull(info.fps)
        assertEquals(23.976f, info.fps!!, 0.001f)
        assertEquals(3, info.droppedFrames)
        assertEquals(14_500L, info.bufferHeadwayMs)
        assertEquals(1.25f, info.playbackSpeed, 0.001f)
        assertEquals(8_000_000L, info.liveBandwidthEstimate)
    }

    @Test
    fun buildStats_fallsBackToCodecsBandwidthEstimateAndClampsNegativeHeadway() {
        val info = PlayerAnalyticsTracker.buildStats(
            videoWidth = 0,
            videoHeight = 1080,
            videoBitrate = 0,
            videoCodecs = null,
            videoMimeType = "video/hevc",
            audioCodecs = "ec-3",
            audioMimeType = "audio/eac3",
            videoFps = -1f,
            currentPositionMs = 30_000L,
            bufferedPositionMs = 20_000L,
            playbackSpeed = 1.0f,
            lastVideoDecoderName = null,
            lastAudioDecoderName = null,
            droppedFrames = 0,
            lastBandwidthEstimate = 4_200_000L,
        )

        assertEquals("video/hevc", info.videoDecoder)
        assertEquals("ec-3", info.audioDecoder)
        assertNull(info.resolution)
        assertEquals("est. 4200 kbps", info.bitrate)
        assertNull(info.fps)
        assertEquals(0L, info.bufferHeadwayMs)

        val noBitrate = PlayerAnalyticsTracker.buildStats(
            videoWidth = 1280,
            videoHeight = 720,
            videoBitrate = -1,
            videoCodecs = "vp9",
            videoMimeType = null,
            audioCodecs = null,
            audioMimeType = null,
            videoFps = 0f,
            currentPositionMs = 0L,
            bufferedPositionMs = 0L,
            playbackSpeed = 1.0f,
            lastVideoDecoderName = null,
            lastAudioDecoderName = null,
            droppedFrames = 0,
            lastBandwidthEstimate = 0L,
        )
        assertEquals("1280x720", noBitrate.resolution)
        assertNull(noBitrate.bitrate)
        assertNull(noBitrate.fps)
    }

    @Test
    fun reset_clearsNullSafeStatsOnNullExoPlayer() {
        val tracker = PlayerAnalyticsTracker(onTracksChanged = {})
        tracker.reset()
        assertNull(tracker.getPlayerStats(null))
    }
}
