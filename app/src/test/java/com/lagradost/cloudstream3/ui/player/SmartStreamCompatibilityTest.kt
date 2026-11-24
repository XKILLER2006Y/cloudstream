package com.lagradost.cloudstream3.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartStreamCompatibilityTest {

    @Test
    fun `dolby vision and hevc 10bit are penalized when unsupported and neutral when supported`() {
        val dvScore = SmartStreamCompatibility.compatibilityAdjustment(
            linkName = "Driveseed [BLURAY DOLBYVISION HDR HEVC DDP5 DTS-HDMA X265] [23.32GB]",
            linkUrl = "https://example.com/The.Odyssey.2026.DV.HEVC.mkv",
            supportsDolbyVision = false,
            supportsHevc10Bit = false,
        )
        assertEquals(-25_000, dvScore)

        val tenBitScore = SmartStreamCompatibility.compatibilityAdjustment(
            linkName = "Movie 2160p HDR10+ 10bit x265",
            linkUrl = "https://example.com/movie.mkv",
            supportsDolbyVision = false,
            supportsHevc10Bit = false,
        )
        assertEquals(-15_000, tenBitScore)

        val sdr1080pScore = SmartStreamCompatibility.compatibilityAdjustment(
            linkName = "Driveseed [WEB-DL DDP5 X264] [3.35GB] 1080p",
            linkUrl = "https://example.com/The.Odyssey.2026.1080p.x264.mkv",
            supportsDolbyVision = false,
            supportsHevc10Bit = false,
        )
        assertEquals(0, sdr1080pScore)
        assertTrue(sdr1080pScore > dvScore)

        assertEquals(
            0,
            SmartStreamCompatibility.compatibilityAdjustment(
                linkName = "BLURAY DOLBYVISION HDR HEVC",
                linkUrl = null,
                supportsDolbyVision = true,
                supportsHevc10Bit = true,
            )
        )
    }

    @Test
    fun `sanitizeStreamUrl encodes spaces and brackets in path without breaking authority or encoded sequences`() {
        val raw = "https://worker-soft-fire-8a64.example.workers.dev/abc::def/The Odyssey (2026) IMAX [Hindi DDP 5.1].mkv"
        val expected = "https://worker-soft-fire-8a64.example.workers.dev/abc::def/The%20Odyssey%20(2026)%20IMAX%20%5BHindi%20DDP%205.1%5D.mkv"
        assertEquals(expected, SmartStreamCompatibility.sanitizeStreamUrl(raw))

        // Already encoded sequences must not be double-encoded
        assertEquals(expected, SmartStreamCompatibility.sanitizeStreamUrl(expected))

        // IPv6 host brackets in authority must stay untouched while query/path brackets are encoded
        val ipv6 = "https://[::1]:8080/video [1080p].mp4"
        assertEquals("https://[::1]:8080/video%20%5B1080p%5D.mp4", SmartStreamCompatibility.sanitizeStreamUrl(ipv6))

        // Non-HTTP schemes stay untouched
        val contentUri = "content://media/external/video/My Video [1].mp4"
        assertEquals(contentUri, SmartStreamCompatibility.sanitizeStreamUrl(contentUri))
    }
}
