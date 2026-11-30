package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class PerformanceEnhancementsTest {

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Before
    fun setUp() {
        GhostScanner.testClient = null
        GhostScanner.clearProbeCache()
    }

    @After
    fun tearDown() {
        GhostScanner.testClient = null
        GhostScanner.clearProbeCache()
    }

    @Test
    fun subscriptionWorkManager_checksEmptySubscriptionsBeforeSetForeground() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/services/SubscriptionWorkManager.kt")
            .readText()
        val emptyIdx = src.indexOf("if (subscriptions.isEmpty())")
        val fgIdx = src.indexOf("setForeground(foregroundInfo)")
        assertTrue("Expected empty subscription guard before setForeground", emptyIdx in 1 until fgIdx)
    }

    @Test
    fun ghostScanner_pingClosesResponseAndCachesProbeClient() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/network/GhostScanner.kt")
            .readText()
        assertTrue("pingProvider must close okhttpResponse via .use", src.contains(".okhttpResponse.use { it.code }"))
        assertTrue("pingProvider HEAD must close response via .use", src.contains("probeClient.newCall(req).execute().use { it.code }"))
        assertTrue("getProbeClient must reuse cachedProbeClient", src.contains("cachedProbeClient?.takeIf"))
    }

    @Test
    fun ghostScanner_probeUrlSkipsHeadForKnownMp4AndM3u8() = runBlocking {
        val headCount = AtomicInteger(0)
        val getCount = AtomicInteger(0)
        val mp4Header = byteArrayOf(0x00, 0x00, 0x00, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
        val tsBytes = byteArrayOf(0x47, 0x40, 0x00, 0x10)
        val playlist = "#EXTM3U\n#EXT-X-TARGETDURATION:10\n#EXTINF:10.0,\nseg0.ts\n"

        GhostScanner.testClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                if (req.method.equals("HEAD", ignoreCase = true)) {
                    headCount.incrementAndGet()
                } else {
                    getCount.incrementAndGet()
                }
                val url = req.url.toString()
                when {
                    url.endsWith("video.mp4") -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(206)
                        .message("Partial Content")
                        .header("Content-Type", "video/mp4")
                        .body(mp4Header.toResponseBody("video/mp4".toMediaType()))
                        .build()
                    url.endsWith("master.m3u8") -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/vnd.apple.mpegurl")
                        .body(playlist.toResponseBody("application/vnd.apple.mpegurl".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(tsBytes.toResponseBody("video/mp2t".toMediaType()))
                        .build()
                }
            }
            .build()

        val mp4Link = newExtractorLink("Src", "MP4", "https://cdn.example.com/video.mp4", ExtractorLinkType.VIDEO) {
            quality = Qualities.P1080.value
        }
        val mp4Res = GhostScanner.probeUrl(mp4Link)
        assertFalse("Valid MP4 must not be dead", mp4Res.isDead)
        assertEquals(0, headCount.get())
        assertEquals(1, getCount.get())

        val hlsLink = newExtractorLink("Src", "HLS", "https://cdn.example.com/master.m3u8", ExtractorLinkType.M3U8) {
            quality = Qualities.P1080.value
        }
        val hlsRes = GhostScanner.probeUrl(hlsLink)
        assertFalse("Valid HLS must not be dead", hlsRes.isDead)
        assertEquals("Known HLS must send 0 HEAD requests", 0, headCount.get())
    }

    @Test
    fun generatorPlayer_and_repoLinkGenerator_concurrencyOptimizationsPresent() {
        val genSrc = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt")
            .readText()
        assertTrue("Cross-provider failover must use bounded Semaphore(3)", genSrc.contains("Semaphore(3)"))
        assertTrue("Cross-provider failover must bound candidate latency", genSrc.contains("withTimeoutOrNull(7_000L)"))

        val repoSrc = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/RepoLinkGenerator.kt")
            .readText()
        assertTrue("RepoLinkGenerator must deduplicate in-flight extractions", repoSrc.contains("private val inFlight = ConcurrentHashMap"))
        assertEquals(
            "Duplicate linkCache.add(link) must be removed",
            1,
            Regex("""currentCache\.linkCache\.add\(link\)""").findAll(repoSrc).count()
        )
    }
}
