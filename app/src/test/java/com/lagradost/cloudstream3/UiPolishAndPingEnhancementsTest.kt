package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.network.StreamProbeResult
import com.lagradost.cloudstream3.ui.player.GeneratorPlayer
import com.lagradost.cloudstream3.ui.player.SubtitleData
import com.lagradost.cloudstream3.ui.player.SubtitleOrigin
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.runBlocking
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
        GhostScanner.clearProbeCache()
    }

    @After
    fun tearDown() {
        GhostScanner.clearProbeCache()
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
    fun formatExtractorLink_usesNonBreakingSpacesInLatencyBadge() = runBlocking {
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
        assertTrue("Badge must use non-breaking spaces", formatted.contains("[⚡\u00A0281ms\u00A0🟢]"))
        assertFalse("Badge must not split with breaking spaces", formatted.contains("[⚡ 281ms 🟢]"))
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
        assertTrue(ghost.contains("if (headCode == 405 || headCode == 400 || headCode == 501)"))
    }
}
