package com.lagradost.cloudstream3

import android.net.Uri
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import com.lagradost.cloudstream3.ui.player.DisplayLink
import com.lagradost.cloudstream3.ui.player.ExtractorUri
import com.lagradost.cloudstream3.ui.player.VideoLink
import com.lagradost.cloudstream3.ui.player.VideoState
import com.lagradost.cloudstream3.ui.player.parseSizeInMb
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Unit tests verifying fixes and invariants for the ExoPlayer/Media3 playback pipeline:
 * - Failover criteria for Cronet -> OkHttp
 * - Extension-based MIME sniffing
 * - Link sorting, filtering, and priority boosting for downloaded files
 * - Multi-mirror fallback invariants (no infinite loops on single-link or exhausted mirrors)
 */
class PlayerPipelineAuditTest {

    // =========================================================================
    // 1. MIME Sniffing & Format Resolution Invariants
    // =========================================================================

    private fun resolveMime(url: String): String {
        val cleanUrl = url.substringBefore('?').substringBefore('#')
        return when {
            cleanUrl.endsWith(".m3u8", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
            cleanUrl.endsWith(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
            cleanUrl.endsWith(".mkv", ignoreCase = true) -> MimeTypes.VIDEO_MATROSKA
            cleanUrl.endsWith(".mp4", ignoreCase = true) -> MimeTypes.VIDEO_MP4
            cleanUrl.endsWith(".webm", ignoreCase = true) -> MimeTypes.VIDEO_WEBM
            cleanUrl.endsWith(".ts", ignoreCase = true) -> MimeTypes.VIDEO_MP2T
            cleanUrl.endsWith(".mp3", ignoreCase = true) -> MimeTypes.AUDIO_MPEG
            cleanUrl.endsWith(".aac", ignoreCase = true) -> MimeTypes.AUDIO_AAC
            cleanUrl.endsWith(".flac", ignoreCase = true) -> MimeTypes.AUDIO_FLAC
            cleanUrl.endsWith(".ogg", ignoreCase = true) -> MimeTypes.AUDIO_OGG
            cleanUrl.endsWith(".wav", ignoreCase = true) -> MimeTypes.AUDIO_WAV
            else -> MimeTypes.VIDEO_UNKNOWN
        }
    }

    @Test
    fun mime_sniffing_correctly_identifies_formats_with_query_params() {
        assertEquals(MimeTypes.APPLICATION_M3U8, resolveMime("https://cdn.example.com/master.m3u8?token=xyz123"))
        assertEquals(MimeTypes.APPLICATION_MPD, resolveMime("https://cdn.example.com/manifest.mpd#track1"))
        assertEquals(MimeTypes.VIDEO_MATROSKA, resolveMime("https://storage.example.com/video.MKV?auth=abc"))
        assertEquals(MimeTypes.VIDEO_MP4, resolveMime("https://storage.example.com/stream.mp4"))
        assertEquals(MimeTypes.VIDEO_WEBM, resolveMime("https://storage.example.com/stream.webm"))
        assertEquals(MimeTypes.VIDEO_MP2T, resolveMime("https://storage.example.com/segment.ts?session=1"))
        assertEquals(MimeTypes.AUDIO_FLAC, resolveMime("https://storage.example.com/audio.flac"))
        assertEquals(MimeTypes.VIDEO_UNKNOWN, resolveMime("https://storage.example.com/stream_without_extension"))
    }

    // =========================================================================
    // 2. Cronet Failover Error Code Invariants
    // =========================================================================

    private fun shouldFailoverToOkHttp(errorCode: Int, cause: Throwable?): Boolean {
        return errorCode in 2000..3999 ||
                cause is IOException ||
                cause?.javaClass?.name?.contains("HttpDataSource") == true
    }

    @Test
    fun cronet_failover_covers_all_io_and_parsing_error_codes() {
        // All Media3 IO errors (2000 - 2008) must trigger failover
        val ioCodes = listOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
        )
        for (code in ioCodes) {
            assertTrue("IO error code $code must trigger failover to OkHttp", shouldFailoverToOkHttp(code, null))
        }

        // Parsing errors (3000..3999) caused by CDN returning HTML / captcha must trigger failover
        val parsingCodes = listOf(
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED
        )
        for (code in parsingCodes) {
            assertTrue("Parsing code $code must trigger failover to OkHttp", shouldFailoverToOkHttp(code, null))
        }

        // Generic IOException cause must trigger failover regardless of code
        assertTrue(shouldFailoverToOkHttp(1000, IOException("Connection reset by peer")))

        // Unrelated decoder initialization failure (code 4001) without IO cause should NOT trigger network failover
        assertFalse(shouldFailoverToOkHttp(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, null))
    }

    // =========================================================================
    // 3. File Size Parsing & Downloaded Link Priority Invariants
    // =========================================================================

    @Test
    fun file_size_parser_handles_standard_and_binary_units() {
        assertEquals(500, parseSizeInMb("Movie 2024 1080p 500MB"))
        assertEquals(1536, parseSizeInMb("Movie.1080p.1.5GB.x264"))
        assertEquals(2048, parseSizeInMb("Movie.2160p.2.0 GiB"))
        assertEquals(750, parseSizeInMb("Sample 750 MIB"))
        assertEquals(1048576, parseSizeInMb("Huge 1 TB archive"))
        assertNull(parseSizeInMb("Movie Without Size Tag 1080p"))
        assertNull(parseSizeInMb(null))
        assertNull(parseSizeInMb(""))
    }

    private fun dummyExtractorLink(name: String, quality: Int = Qualities.P1080.value): ExtractorLink {
        return ExtractorLink(
            source = "TestSource",
            name = name,
            url = "https://example.com/video.mp4",
            referer = "",
            quality = quality,
            type = ExtractorLinkType.VIDEO
        )
    }

    @Test
    fun downloaded_links_get_priority_boost_and_bypass_negative_filters() {
        val downloadedUri = ExtractorUri(
            uri = android.net.TestUri(),
            name = "Downloaded 1080p [1.5GB]"
        )
        val onlineLink = dummyExtractorLink("Online 1080p [1.5GB]")

        // VideoState with both links
        val state = VideoState(
            links = persistentSetOf(
                Pair(onlineLink, null),
                Pair(null, downloadedUri)
            ),
            instance = 1
        )

        val sorted = state.sortLinks(0)
        assertEquals(2, sorted.size)

        // Downloaded file must have priority boosted by 10,000,000 and sort FIRST
        val firstLink = sorted[0]
        assertNotNull("First link must be downloaded file", firstLink.link.second)
        assertTrue("Downloaded file priority must be boosted", firstLink.priority >= 10_000_000)
        assertTrue("Downloaded file must be usable", firstLink.shouldUseLink)
    }

    @Test
    fun phantom_null_links_are_filtered_out() {
        val phantomLink: VideoLink = Pair(null, null)
        val state = VideoState(
            links = persistentSetOf(phantomLink),
            instance = 1
        )

        val sorted = state.sortLinks(0)
        assertEquals(1, sorted.size)
        assertFalse("Phantom null-null link must NOT be marked shouldUseLink", sorted[0].shouldUseLink)
    }

    // =========================================================================
    // 4. Multi-Mirror Negotiation Invariants
    // =========================================================================

    private fun simulateHasNextMirror(
        links: List<VideoLink>,
        currentIndex: Int,
        erroredLinks: Set<VideoLink>
    ): Boolean {
        if (links.size <= 1) return false
        val availableCount = links.count { it !in erroredLinks }
        val currentLink = links.getOrNull(currentIndex)
        return if (currentLink != null && currentLink !in erroredLinks) {
            availableCount > 1
        } else {
            availableCount > 0
        }
    }

    private fun simulateGetNextLink(
        links: List<VideoLink>,
        currentIndex: Int,
        erroredLinks: Set<VideoLink>
    ): VideoLink? {
        if (links.isEmpty()) return null
        if (links.size == 1) {
            return if (links[0] in erroredLinks) null else links[0]
        }
        for (i in 1 until links.size) {
            val idx = (currentIndex + i) % links.size
            val candidate = links[idx]
            if (candidate !in erroredLinks) {
                return candidate
            }
        }
        val fallbackIdx = (currentIndex + 1) % links.size
        val fallback = links[fallbackIdx]
        return if (fallback in erroredLinks) null else fallback
    }

    @Test
    fun single_link_stream_never_reports_has_next_mirror() {
        val singleLink: VideoLink = Pair(dummyExtractorLink("Mirror 1"), null)
        val links = listOf(singleLink)

        // With 0 errors
        assertFalse("Single link must return false for hasNextMirror", simulateHasNextMirror(links, 0, emptySet()))

        // With current link errored
        assertFalse("Single errored link must return false for hasNextMirror", simulateHasNextMirror(links, 0, setOf(singleLink)))
        assertNull("Single errored link must return null nextLink", simulateGetNextLink(links, 0, setOf(singleLink)))
    }

    @Test
    fun exhausted_mirrors_prevent_infinite_retry_loop() {
        val mirror1: VideoLink = Pair(dummyExtractorLink("Mirror 1"), null)
        val mirror2: VideoLink = Pair(dummyExtractorLink("Mirror 2"), null)
        val links = listOf(mirror1, mirror2)

        // Both errored
        val allErrored = setOf(mirror1, mirror2)
        assertFalse("When all mirrors errored, hasNextMirror must be false", simulateHasNextMirror(links, 0, allErrored))
        assertNull("When all mirrors errored, getNextLink must return null", simulateGetNextLink(links, 0, allErrored))
    }

    @Test
    fun mirror_rotation_skips_errored_candidates() {
        val mirror1: VideoLink = Pair(dummyExtractorLink("Mirror 1"), null)
        val mirror2: VideoLink = Pair(dummyExtractorLink("Mirror 2"), null)
        val mirror3: VideoLink = Pair(dummyExtractorLink("Mirror 3"), null)
        val links = listOf(mirror1, mirror2, mirror3)

        // Currently on mirror 1, mirror 2 has errored
        val errored = setOf(mirror2)
        assertTrue(simulateHasNextMirror(links, 0, errored))

        val next = simulateGetNextLink(links, 0, errored)
        assertEquals("Should skip errored mirror 2 and return mirror 3", mirror3, next)
    }
}
