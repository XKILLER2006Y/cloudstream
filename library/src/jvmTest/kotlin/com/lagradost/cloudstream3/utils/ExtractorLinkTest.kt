package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.AudioFile
import com.lagradost.cloudstream3.newAudioFile
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExtractorLinkTest {

    @Test
    fun newExtractorLink_infers_m3u8_case_insensitive_and_query_param() = runBlocking {
        val link1 = newExtractorLink("Src", "Name", "https://cdn.example.com/hls/master.M3U8")
        assertEquals(ExtractorLinkType.M3U8, link1.type)
        assertEquals("https://cdn.example.com/hls/master.M3U8", link1.url)

        val link2 = newExtractorLink("Src", "Name", "https://cdn.example.com/api/video?format=m3u8&token=xyz")
        assertEquals(ExtractorLinkType.M3U8, link2.type)

        val link3 = newExtractorLink("Src", "Name", "https://cdn.example.com/stream.m3u8/")
        assertEquals(ExtractorLinkType.M3U8, link3.type)
    }

    @Test
    fun newExtractorLink_infers_dash_case_insensitive_and_query() = runBlocking {
        val link1 = newExtractorLink("Src", "Name", "https://cdn.example.com/dash/manifest.MPD")
        assertEquals(ExtractorLinkType.DASH, link1.type)

        val link2 = newExtractorLink("Src", "Name", "https://cdn.example.com/api/stream?type=mpd")
        assertEquals(ExtractorLinkType.DASH, link2.type)
    }

    @Test
    fun newExtractorLink_normalizes_protocol_relative_urls() = runBlocking {
        val link = newExtractorLink("Src", "Name", "//cdn.example.com/stream.m3u8")
        assertEquals("https://cdn.example.com/stream.m3u8", link.url)
        assertEquals(ExtractorLinkType.M3U8, link.type)
    }

    @Test
    fun newExtractorLink_infers_magnet_and_torrent() = runBlocking {
        val linkMagnet = newExtractorLink("Src", "Name", "magnet:?xt=urn:btih:xyz123")
        assertEquals(ExtractorLinkType.MAGNET, linkMagnet.type)

        val linkTorrent = newExtractorLink("Src", "Name", "https://site.org/downloads/movie.torrent")
        assertEquals(ExtractorLinkType.TORRENT, linkTorrent.type)
    }

    @Test
    fun newExtractorLink_defaults_to_video_for_regular_media() = runBlocking {
        val link = newExtractorLink("Src", "Name", "https://cdn.example.com/video.mp4")
        assertEquals(ExtractorLinkType.VIDEO, link.type)
        assertEquals("video/mp4", link.type.getMimeType())
    }

    @Test
    fun getAllHeaders_merges_referer_case_insensitively_without_duplicates() = runBlocking {
        // Case 1: referer property set, headers empty
        val link1 = newExtractorLink("Src", "Name", "https://cdn.com/stream.m3u8") {
            this.referer = "https://ref.com"
        }
        assertEquals(mapOf("referer" to "https://ref.com"), link1.getAllHeaders())

        // Case 2: headers already has "Referer" with different casing
        val link2 = newExtractorLink("Src", "Name", "https://cdn.com/stream.m3u8") {
            this.referer = "https://override.com"
            this.headers = mapOf("Referer" to "https://original.com", "Authorization" to "Bearer token")
        }
        val headers2 = link2.getAllHeaders()
        // Preserves original case and does NOT produce duplicate "referer" key
        assertEquals("https://original.com", headers2["Referer"])
        assertEquals(null, headers2["referer"])
        assertEquals("Bearer token", headers2["Authorization"])
        assertEquals(2, headers2.size)

        // Case 3: headers has blank referer, should be populated from link.referer
        val link3 = newExtractorLink("Src", "Name", "https://cdn.com/stream.m3u8") {
            this.referer = "https://active.com"
            this.headers = mapOf("Referer" to "   ")
        }
        val headers3 = link3.getAllHeaders()
        assertEquals("https://active.com", headers3["Referer"])
        assertEquals(1, headers3.size)
    }

    @Test
    fun getAllHeaders_sanitizes_malformed_keys_and_crlf() = runBlocking {
        val link = newExtractorLink("Src", "Name", "https://cdn.com/stream.m3u8") {
            this.headers = mapOf(
                "" to "dropped",
                "   " to "dropped2",
                "User-Agent\r\n" to "SafeAgent\r\n",
                "X-Custom-Header" to "  clean value  "
            )
            this.referer = "https://valid.com\r\n"
        }
        val headers = link.getAllHeaders()
        assertFalse(headers.containsKey(""))
        assertFalse(headers.containsKey("   "))
        assertEquals("SafeAgent", headers["User-Agent"])
        assertEquals("clean value", headers["X-Custom-Header"])
        assertEquals("https://valid.com", headers["referer"])
    }

    @Test
    fun audioTracks_initialization_and_attachment() = runBlocking {
        val audio1 = newAudioFile("https://cdn.com/audio_en.m4a") {
            this.headers = mapOf("Authorization" to "Bearer aud")
        }
        val audio2 = newAudioFile("https://cdn.com/audio_jp.m4a")

        val link = newExtractorLink("Src", "Name", "https://cdn.com/video.mp4") {
            this.audioTracks = listOf(audio1, audio2)
        }

        assertEquals(2, link.audioTracks.size)
        assertEquals("https://cdn.com/audio_en.m4a", link.audioTracks[0].url)
        assertEquals(mapOf("Authorization" to "Bearer aud"), link.audioTracks[0].headers)
        assertEquals("https://cdn.com/audio_jp.m4a", link.audioTracks[1].url)
    }
}
