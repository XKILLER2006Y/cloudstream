package com.lagradost.cloudstream3.utils

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class M3u8HelperTest {
    private lateinit var server: HttpServer
    private lateinit var host: String
    private val requestedPaths: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val segment = ByteArray(256) { (it or 0x80).toByte() }

    @BeforeTest
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        host = "127.0.0.1:${server.address.port}"
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            requestedPaths += path
            val body = when (path) {
                "/a/b/index.m3u8" -> playlist(key = null).encodeToByteArray()
                "/a/b/encrypted.m3u8" -> playlist(key = "/keys/k.bin").encodeToByteArray()
                "/a/b/seg0.ts", "/root/seg1.ts", "/proto/seg2.ts" -> segment
                "/keys/k.bin" -> ByteArray(16)
                else -> null
            }
            val bytes = body ?: "404 not found".encodeToByteArray()
            exchange.sendResponseHeaders(if (body == null) 404 else 200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @AfterTest
    fun tearDown() {
        server.stop(0)
    }

    private fun playlist(key: String?): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#EXT-X-TARGETDURATION:10")
        if (key != null) appendLine("#EXT-X-KEY:METHOD=AES-128,URI=\"$key\"")
        appendLine("#EXTINF:10.0,")
        appendLine("seg0.ts")
        appendLine("#EXTINF:10.0,")
        appendLine("/root/seg1.ts")
        appendLine("#EXTINF:10.0,")
        appendLine("//$host/proto/seg2.ts")
        appendLine("#EXT-X-ENDLIST")
    }

    @Test
    fun hslLazyResolvesSegmentUrlsAgainstPlaylistUrl() = runBlocking {
        val data = M3u8Helper2.hslLazy(
            M3u8Helper.M3u8Stream("http://$host/a/b/index.m3u8?token=abc"),
            requireAudio = false,
        )

        assertEquals(
            listOf(
                "http://$host/a/b/seg0.ts",
                "http://$host/root/seg1.ts",
                "http://$host/proto/seg2.ts",
            ),
            data.allTsLinks.map { it.url },
        )
        for (index in 0 until data.size) {
            assertContentEquals(segment, data.resolveLink(index))
        }
    }

    @Test
    fun hslLazyResolvesKeyUrlAgainstPlaylistUrl() = runBlocking {
        M3u8Helper2.hslLazy(
            M3u8Helper.M3u8Stream("http://$host/a/b/encrypted.m3u8"),
            requireAudio = false,
        )

        assertTrue("/keys/k.bin" in requestedPaths, "requested: $requestedPaths")
    }

    @Test
    fun m3u8Generation_does_not_drop_media_playlists_with_crlf_endings() = runBlocking {
        // CRLF-terminated Media Playlist (common on Windows CDN servers)
        val crlfPlaylist = "#EXTM3U\r\n#EXT-X-VERSION:3\r\n#EXT-X-TARGETDURATION:10\r\n#EXTINF:10.0,\r\nseg0.ts\r\n#EXT-X-ENDLIST\r\n"
        server.createContext("/crlf.m3u8") { exchange ->
            val bytes = crlfPlaylist.encodeToByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }

        val result = M3u8Helper2.m3u8Generation(
            M3u8Helper.M3u8Stream("http://$host/crlf.m3u8"),
            returnThis = true
        )

        assertEquals(1, result.size)
        assertEquals("http://$host/crlf.m3u8", result[0].streamUrl)
    }

    @Test
    fun m3u8Generation_returns_original_link_when_network_fetch_fails() = runBlocking {
        // Port 1 will fail with ConnectException
        val failingUrl = "http://127.0.0.1:1/network_failure.m3u8"
        val result = M3u8Helper2.m3u8Generation(
            M3u8Helper.M3u8Stream(failingUrl),
            returnThis = true
        )

        // Resilient fallback ensures found streams are not silently dropped when network fails
        assertEquals(1, result.size)
        assertEquals(failingUrl, result[0].streamUrl)
    }

    @Test
    fun hls_parser_handles_blank_lines_and_comments_after_stream_inf() {
        val masterPlaylistWithComments = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720
            
            # This is a comment before the URI
            http://$host/720p.m3u8
        """.trimIndent()

        val parsed = HlsPlaylistParser.parse("http://$host/master.m3u8", masterPlaylistWithComments)
        kotlin.test.assertNotNull(parsed)
        assertEquals(1, parsed.variants.size)
        assertEquals("http://$host/720p.m3u8", parsed.variants[0].url.toString())
    }

    @Test
    fun hslLazy_parses_key_with_reordered_attributes() = runBlocking {
        // HLS RFC allows attributes in any order inside #EXT-X-KEY
        val reorderedKeyPlaylist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:10
            #EXT-X-KEY:METHOD=AES-128,KEYFORMAT="identity",URI="/keys/k.bin",IV=0x00000000000000000000000000000001
            #EXTINF:10.0,
            seg0.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        server.createContext("/reordered.m3u8") { exchange ->
            val bytes = reorderedKeyPlaylist.encodeToByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }

        val data = M3u8Helper2.hslLazy(
            M3u8Helper.M3u8Stream("http://$host/reordered.m3u8"),
            requireAudio = false
        )
        assertTrue(data.isEncrypted)
        assertEquals(1, data.size)
    }
}
