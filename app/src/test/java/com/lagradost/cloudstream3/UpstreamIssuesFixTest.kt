package com.lagradost.cloudstream3

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.lagradost.cloudstream3.actions.buildTempM3U8Content
import com.lagradost.cloudstream3.ui.player.DynamicRangeCompressor
import com.lagradost.cloudstream3.ui.player.GeneratorPlayer
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class UpstreamIssuesFixTest {

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Test
    fun subtitleAutoSelectNone_disablesFallbackAcrossVariants() {
        assertTrue(GeneratorPlayer.isAutoSelectSubtitlesDisabled("None"))
        assertTrue(GeneratorPlayer.isAutoSelectSubtitlesDisabled("none"))
        assertTrue(GeneratorPlayer.isAutoSelectSubtitlesDisabled("  None  "))
        assertTrue(GeneratorPlayer.isAutoSelectSubtitlesDisabled(""))
        assertTrue(GeneratorPlayer.isAutoSelectSubtitlesDisabled("Aucune", localizedNone = "Aucune"))

        assertFalse(GeneratorPlayer.isAutoSelectSubtitlesDisabled(null))
        assertFalse(GeneratorPlayer.isAutoSelectSubtitlesDisabled("en"))
        assertFalse(GeneratorPlayer.isAutoSelectSubtitlesDisabled("hi"))
    }

    @Test
    fun compressorFlush_rampsSmoothlyWithoutStepSpike_pcmFloat() {
        val compressor = DynamicRangeCompressor().apply {
            enabled = true
            threshold = -24f
            ratio = 8f
            attackMs = 5f
            releaseMs = 400f
            makeupGain = 12f
        }
        val sampleRate = 48_000
        val channels = 2
        compressor.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_FLOAT))

        val warmupFrames = 512
        val warmupBuf = ByteBuffer.allocateDirect(warmupFrames * channels * 4).order(ByteOrder.nativeOrder())
        repeat(warmupFrames * channels) { warmupBuf.putFloat(0.25f) }
        warmupBuf.flip()
        compressor.queueInput(warmupBuf)
        compressor.getOutput()

        compressor.flush()

        val testFrames = 480
        val testBuf = ByteBuffer.allocateDirect(testFrames * channels * 4).order(ByteOrder.nativeOrder())
        repeat(testFrames * channels) { testBuf.putFloat(0.25f) }
        testBuf.flip()
        compressor.queueInput(testBuf)
        val out = compressor.getOutput()

        val firstLeft = out.getFloat()
        out.getFloat()
        assertTrue("First sample after flush should be finite", firstLeft.isFinite())
        assertTrue(
            "First sample after flush ($firstLeft) must ramp near 1x (0.25) rather than snapping +12 dB (~1.0)",
            abs(firstLeft - 0.25f) < 0.1f,
        )

        out.rewind()
        while (out.hasRemaining()) {
            val s = out.getFloat()
            assertTrue("Sample $s must be finite", s.isFinite())
            assertTrue("Sample $s must stay within [-1f, 1f]", s in -1f..1f)
        }
    }

    @Test
    fun compressorFlush_rampsSmoothlyWithoutStepSpike_pcm16Bit() {
        val compressor = DynamicRangeCompressor().apply {
            enabled = true
            threshold = -24f
            ratio = 8f
            attackMs = 5f
            releaseMs = 400f
            makeupGain = 12f
        }
        val sampleRate = 48_000
        val channels = 2
        compressor.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_16BIT))

        val warmupFrames = 512
        val warmupBuf = ByteBuffer.allocateDirect(warmupFrames * channels * 2).order(ByteOrder.nativeOrder())
        repeat(warmupFrames * channels) { warmupBuf.putShort(8192) }
        warmupBuf.flip()
        compressor.queueInput(warmupBuf)
        compressor.getOutput()

        compressor.flush()

        val testFrames = 480
        val testBuf = ByteBuffer.allocateDirect(testFrames * channels * 2).order(ByteOrder.nativeOrder())
        repeat(testFrames * channels) { testBuf.putShort(8192) }
        testBuf.flip()
        compressor.queueInput(testBuf)
        val out = compressor.getOutput()

        val firstSample = out.getShort().toInt()
        assertEquals(testFrames * channels * 2, out.limit())
        assertTrue(
            "First 16-bit sample after flush ($firstSample) must start near unity (8192) without sudden +12dB clipping",
            firstSample in 7500..11000,
        )
    }

    @Test
    fun tempM3U8Content_preservesRefererAndUserAgent() = runBlocking {
        val linkWithHeaders = newExtractorLink(
            source = "MirrorA",
            name = "1080p HLS",
            url = "https://cdn.example.com/master.m3u8",
            type = ExtractorLinkType.M3U8,
        ) {
            referer = "https://player.example.com/embed"
            headers = mapOf("user-agent" to "CloudStreamTest/4.9.1")
        }
        val bareLink = newExtractorLink(
            source = "MirrorB",
            name = "720p MP4",
            url = "https://cdn.example.com/video.mp4",
            type = ExtractorLinkType.VIDEO,
        )

        val m3u8 = buildTempM3U8Content(listOf(linkWithHeaders, bareLink))
        assertTrue(m3u8.startsWith("#EXTM3U\n#EXT-X-VERSION:3"))
        assertTrue(m3u8.contains("#EXTINF:0,1080p HLS"))
        assertTrue(m3u8.contains("#EXTVLCOPT:http-referrer=https://player.example.com/embed"))
        assertTrue(m3u8.contains("#EXTVLCOPT:http-user-agent=CloudStreamTest/4.9.1"))
        assertTrue(m3u8.contains("https://cdn.example.com/master.m3u8"))
        assertTrue(m3u8.contains("https://cdn.example.com/video.mp4"))
        assertTrue(m3u8.endsWith("#EXT-X-ENDLIST"))
        assertEquals(1, Regex("#EXTVLCOPT:http-referrer=").findAll(m3u8).count())
    }

    @Test
    fun tvTunnelingAndLiveSegmentAndBandwidthChecks_presentInPlayerSource() {
        val playerSrc = resolveProjectFile(
            "app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt"
        ).readText()
        assertTrue(playerSrc.contains("setPrioritizeTimeOverSizeThresholds(!isLowRam)"))
        assertTrue(playerSrc.contains("setInitialBitrateEstimate(initialBitrateEstimate)"))
        assertTrue(playerSrc.contains("isCurrentStreamLive"))
        assertTrue(playerSrc.contains("tunneled_playback_key"))

        val subSrc = resolveProjectFile(
            "app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/SubtitlesFragment.kt"
        ).readText()
        assertTrue(subSrc.contains("CommonActivity.isInPIPMode"))
    }
}
