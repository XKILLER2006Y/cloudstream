package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.network.ProviderStatusTier
import com.lagradost.cloudstream3.network.SourceHealthTier
import com.lagradost.cloudstream3.network.StreamProbeResult
import com.lagradost.cloudstream3.ui.player.GeneratorPlayer
import com.lagradost.cloudstream3.ui.player.SubtitleData
import com.lagradost.cloudstream3.ui.player.SubtitleOrigin
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.ProviderHealthHelper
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

class UiPolishAndPingEnhancementsTest {

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Before
    fun setUp() {
        GhostScanner.testClient = null
        GhostScanner.clearAllHealthForTest()
        ProviderHealthHelper.clear()
    }

    @After
    fun tearDown() {
        GhostScanner.testClient = null
        GhostScanner.clearAllHealthForTest()
        ProviderHealthHelper.clear()
    }

    @Test
    fun mainActivity_consumesInsetsInsideLiquidGlassDock() {
        val mainAct = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt").readText()
        assertTrue(mainAct.contains("navView.setPadding(0, 0, 0, 0)"))
        assertTrue(mainAct.contains("WindowInsetsCompat.CONSUMED"))

        val xml = resolveProjectFile("app/src/main/res/layout/activity_main.xml").readText()
        assertTrue(xml.contains("""android:layout_gravity="center_vertical""""))
    }

    @Test
    fun buildUniqueSubtitleLabels_deduplicatesNumericSuffixesWhileKeepingDescriptiveOnes() {
        fun sub(name: String, suffix: String, idx: Int) = SubtitleData(
            originalName = name,
            nameSuffix = suffix,
            url = "https://subs.example.com/$idx.srt",
            origin = SubtitleOrigin.URL,
            mimeType = "application/x-subrip",
            headers = emptyMap(),
            languageCode = "en"
        )

        val dupes = listOf(
            sub("English", "1", 1),
            sub("English", "1", 2),
            sub("English", "1", 3),
            sub("English", "2", 4),
            sub("English", "2", 5),
        )
        assertEquals(
            listOf("English 1", "English 2", "English 3", "English 4", "English 5"),
            GeneratorPlayer.buildUniqueSubtitleLabels(dupes)
        )

        val mixed = listOf(
            sub("English", "SDH", 1),
            sub("English", "Forced", 2),
        )
        assertEquals(
            listOf("English SDH", "English Forced"),
            GeneratorPlayer.buildUniqueSubtitleLabels(mixed)
        )
    }

    @Test
    fun formatExtractorLink_usesCleanEditorialTagsWithoutEmojis() = runBlocking {
        val link = newExtractorLink(
            source = "MovieBox",
            name = "MovieBox 1080p",
            url = "https://cdn.example.com/movie.mp4",
            type = ExtractorLinkType.VIDEO
        ) {
            quality = Qualities.P1080.value
        }
        GhostScanner.putProbeResult(
            link.url,
            StreamProbeResult(link.url, 281L, 200, false, 0, 5719)
        )
        val formatted = GhostScanner.formatExtractorLink(link)
        assertEquals("MovieBox 1080p · 281ms", formatted)
        listOf("[", "]", "⚡", "🟢", "🟡", "🟠", "🔴", "⏳").forEach { token ->
            assertFalse("Clean format must omit '$token': $formatted", formatted.contains(token))
        }
    }

    @Test
    fun describeExtractorLink_extractsStructuredMetadataAndStripsTrailingTags() = runBlocking {
        val dashLink = newExtractorLink(
            source = "MovieBox",
            name = "MovieBox MP4 (HEVC) (Original Audio) 480p [DASH]",
            url = "https://cdn.example.com/movie-hevc-480p.mpd",
            type = ExtractorLinkType.DASH
        ) {
            quality = Qualities.P480.value
            audioTracks = listOf(
                newAudioFile("https://cdn.example.com/audio-en.m4a"),
                newAudioFile("https://cdn.example.com/audio-hi.m4a"),
            )
        }

        val probing = GhostScanner.describeExtractorLink(dashLink)
        assertEquals("MovieBox MP4 (HEVC) (Original Audio)", probing.title)
        assertEquals("480p", probing.qualityTag)
        assertEquals("DASH", probing.protocolTag)
        assertEquals(2, probing.audioTrackCount)
        assertEquals(SourceHealthTier.PROBING, probing.healthTier)
        assertEquals("Checking…", probing.healthLabel())

        GhostScanner.putProbeResult(dashLink.url, StreamProbeResult(dashLink.url, 140L, 200, false, 0, 5860))
        val fast = GhostScanner.describeExtractorLink(dashLink)
        assertEquals(SourceHealthTier.FAST, fast.healthTier)
        assertEquals(140L, fast.latencyMs)
        assertEquals("140ms", fast.healthLabel())

        GhostScanner.putProbeResult(dashLink.url, StreamProbeResult(dashLink.url, 950L, 200, false, 0, 5050))
        val good = GhostScanner.describeExtractorLink(dashLink)
        assertEquals(SourceHealthTier.GOOD, good.healthTier)
        assertEquals("950ms", good.healthLabel())

        GhostScanner.putProbeResult(dashLink.url, StreamProbeResult(dashLink.url, 2200L, 200, false, 0, 3800))
        val fair = GhostScanner.describeExtractorLink(dashLink)
        assertEquals(SourceHealthTier.FAIR, fair.healthTier)
        assertEquals("2200ms", fair.healthLabel())

        GhostScanner.putProbeResult(dashLink.url, StreamProbeResult(dashLink.url, 4100L, 200, false, 0, 1900))
        val slow = GhostScanner.describeExtractorLink(dashLink)
        assertEquals(SourceHealthTier.SLOW, slow.healthTier)
        assertEquals("4100ms", slow.healthLabel())

        GhostScanner.putProbeResult(dashLink.url, StreamProbeResult(dashLink.url, 500L, 404, true, 100000, -96000))
        val dead = GhostScanner.describeExtractorLink(dashLink)
        assertEquals(SourceHealthTier.DEAD, dead.healthTier)
        assertEquals("Offline", dead.healthLabel())

        val hlsLink = newExtractorLink(
            source = "VidSrc",
            name = "Server 1",
            url = "https://cdn.example.com/hls.m3u8",
            type = ExtractorLinkType.M3U8
        ) {
            quality = Qualities.P1080.value
        }
        val hlsInfo = GhostScanner.describeExtractorLink(hlsLink)
        assertEquals("VidSrc • Server 1", hlsInfo.title)
        assertEquals("1080p", hlsInfo.qualityTag)
        assertEquals("HLS", hlsInfo.protocolTag)
        assertEquals(0, hlsInfo.audioTrackCount)
    }

    @Test
    fun appBuildGradle_usesGitCommitTimestampForBuildDate() {
        val gradle = resolveProjectFile("app/build.gradle.kts").readText()
        assertTrue(gradle.contains("""commandLine("git", "log", "-1", "--format=%ct")"""))
        assertTrue(gradle.contains(".orElse(gitCommitTimestamp)"))
    }

    @Test
    fun providersSheet_and_ghostScanner_supportHeadFirstOnDemandPing() {
        val layout = resolveProjectFile("app/src/main/res/layout/home_select_mainpage.xml").readText()
        assertTrue(layout.contains("provider_ping_refresh_btt"))
        assertTrue(layout.contains("provider_ping_progress"))

        val home = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt").readText()
        assertTrue(home.contains("binding.providerPingRefreshBtt.setOnClickListener"))
        assertTrue(home.contains("forceRefresh = true"))

        val search = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt").readText()
        assertTrue(search.contains("selectMainpageBinding.providerPingRefreshBtt.setOnClickListener"))
        assertTrue(search.contains("forceRefresh = true"))

        val ghost = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/network/GhostScanner.kt").readText()
        assertTrue(ghost.contains(".head()"))
        assertTrue(ghost.contains("if (headCode in setOf(400, 403, 404, 405, 501))"))
    }

    @Test
    fun formatExtractorLink_deduplicatesRedundantTokenSubsetHoster() = runBlocking {
        val redundant = newExtractorLink(
            source = "MovieBox MP4 Hindi Audio",
            name = "MovieBox MP4 (HEVC) (Hindi Audio)",
            url = "https://cdn.example.com/movie-hevc.mp4",
            type = ExtractorLinkType.VIDEO
        ) {
            quality = Qualities.P1080.value
        }
        val formattedRedundant = GhostScanner.formatExtractorLink(redundant)
        assertFalse(
            "Token-subset hoster must not duplicate before title: $formattedRedundant",
            formattedRedundant.contains("•")
        )
        assertTrue(formattedRedundant.startsWith("MovieBox MP4 (HEVC) (Hindi Audio)"))

        val distinct = newExtractorLink(
            source = "VidSrc",
            name = "Server 1",
            url = "https://cdn.example.com/server1.mp4",
            type = ExtractorLinkType.VIDEO
        ) {
            quality = Qualities.P1080.value
        }
        val formattedDistinct = GhostScanner.formatExtractorLink(distinct)
        assertTrue(
            "Distinct hoster prefix must be preserved: $formattedDistinct",
            formattedDistinct.startsWith("VidSrc • Server 1")
        )
    }

    @Test
    fun isPingableProviderUrl_rejectsLoopbackAndPlaceholderHosts() {
        assertFalse(GhostScanner.isPingableProviderUrl("http://localhost"))
        assertFalse(GhostScanner.isPingableProviderUrl("http://127.0.0.1:8080"))
        assertFalse(GhostScanner.isPingableProviderUrl("https://0.0.0.0/api"))
        assertFalse(GhostScanner.isPingableProviderUrl("https://example.com"))
        assertFalse(GhostScanner.isPingableProviderUrl(""))
        assertFalse(GhostScanner.isPingableProviderUrl(null))
        assertTrue(GhostScanner.isPingableProviderUrl("https://h5.aoneroom.com"))
    }

    @Test
    fun pingProvider_catalogFallbackAndProvenPlaybackShield() = runBlocking {
        GhostScanner.testClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                val code = if (url.contains("down.invalid")) 502 else 404
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("Mock $code")
                    .body("".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val catalogApi = object : MainAPI() {
            override var name = "MovieBoxApiTest"
            override var mainUrl = "https://api-only.mock.test"
            override val hasMainPage = true
            override val mainPage = mainPageOf("trending" to "Trending")
            override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
                return newHomePageResponse(
                    HomePageList(
                        name = request.name,
                        list = listOf(newMovieSearchResponse("Inception", "https://api-only.mock.test/m/1", TvType.Movie))
                    )
                )
            }
        }

        val catalogHealth = GhostScanner.pingProvider(catalogApi)
        assertTrue("Catalog API fallback must mark provider online even when root is 404", catalogHealth.isOnline)
        assertTrue(catalogHealth.statusTier != ProviderStatusTier.DEAD)

        GhostScanner.recordPlaybackTelemetry(
            providerName = "ProvenStreamProvider",
            ttffMs = 1200L,
            resolvedHeight = 1080,
            success = true,
            isCamQuality = false
        )
        val brokenRootProvenApi = object : MainAPI() {
            override var name = "ProvenStreamProvider"
            override var mainUrl = "https://down.invalid"
            override val hasMainPage = false
        }
        val preserved = GhostScanner.pingProvider(brokenRootProvenApi)
        assertTrue("Proven streaming provider must not be downgraded to DEAD by root ping", preserved.isOnline)
        assertEquals(1080, preserved.avgResolvedHeight)
    }

    @Test
    fun streamTelemetry_promotesProviderAndRanksAboveSlowOrDead() {
        val provenApi = object : MainAPI() {
            override var name = "Proven1080Api"
            override var mainUrl = "https://proven.example.test"
        }
        val slowApi = object : MainAPI() {
            override var name = "SlowPingApi"
            override var mainUrl = "https://slow.example.test"
        }
        val deadApi = object : MainAPI() {
            override var name = "DeadApi"
            override var mainUrl = "https://dead.example.test"
        }

        GhostScanner.recordSearchLatency("SlowPingApi", latencyMs = 5200L, isSuccess = true)
        GhostScanner.recordStreamExtractionTelemetry("Proven1080Api", extractedLinkCount = 4, maxQualityHeight = 1080)
        GhostScanner.recordStreamProbeSample("Proven1080Api", streamRttMs = 180L, qualityHeight = 1080, isLive = true)
        GhostScanner.recordPlaybackTelemetry("Proven1080Api", ttffMs = 1100L, resolvedHeight = 1080, success = true)

        val provenHealth = GhostScanner.getHealth("Proven1080Api")
        assertTrue(provenHealth?.isOnline == true)
        assertEquals(180L, provenHealth?.latencyMs)

        val ranked = GhostScanner.sortApis(listOf(deadApi, slowApi, provenApi))
        assertEquals("Proven1080Api", ranked.first().name)
    }

    @Test
    fun generatorPlayer_debouncesProbeRedrawAndInvalidatesSortedLinksCache() {
        val player = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt").readText()
        assertTrue(player.contains("scheduleSourceItemsUpdate()"))
        assertTrue(player.contains("providerList.removeCallbacks(it)"))
        assertTrue(player.contains("viewModel.clearSortedLinksCache()"))
        assertTrue(player.contains("recordStreamProbeSample("))
    }

    @Test
    fun searchViewModel_onlyRecordsSearchLatencyWhenVisibleItemsNonEmpty() {
        val svm = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchViewModel.kt").readText()
        val guardIdx = svm.indexOf("if (visibleItems.isNotEmpty())")
        val recordIdx = svm.indexOf("GhostScanner.recordSearchLatency(a.name, elapsed, isSuccess = true)")
        assertTrue(guardIdx >= 0 && recordIdx > guardIdx)
    }
}
