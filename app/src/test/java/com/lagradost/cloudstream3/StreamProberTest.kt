package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.network.StreamProbeResult
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.ProviderHealthHelper
import com.lagradost.cloudstream3.utils.Qualities
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StreamProberTest {

    @Before
    fun setUp() {
        GhostScanner.clearProbeCache()
        ProviderHealthHelper.clear()
    }

    @After
    fun tearDown() {
        GhostScanner.clearProbeCache()
        ProviderHealthHelper.clear()
    }

    private fun createDummyLink(
        source: String,
        name: String,
        url: String,
        quality: Int
    ): ExtractorLink {
        return ExtractorLink(
            source = source,
            name = name,
            url = url,
            referer = "",
            quality = quality,
            type = ExtractorLinkType.VIDEO
        )
    }

    // =========================================================================
    // 1. Composite Quality Score & Resolution Weight Tests
    // =========================================================================

    @Test
    fun score_calculation_rewards_high_resolution_and_low_latency() {
        // Formula: Score = Resolution Weight * 1000 - RTT (ms) - (HTTP Failure Penalty)
        // 4K (2160p): weight 8 -> 8000 - 100 = 7900
        val score4k = GhostScanner.calculateScore(Qualities.P2160.value, 100L, isDead = false, httpCode = 200)
        // 1080p: weight 6 -> 6000 - 100 = 5900
        val score1080Fast = GhostScanner.calculateScore(Qualities.P1080.value, 100L, isDead = false, httpCode = 200)
        // 1080p slow: 6000 - 700 = 5300
        val score1080Slow = GhostScanner.calculateScore(Qualities.P1080.value, 700L, isDead = false, httpCode = 200)
        // 720p: weight 5 -> 5000 - 80 = 4920
        val score720 = GhostScanner.calculateScore(Qualities.P720.value, 80L, isDead = false, httpCode = 200)

        assertEquals(7900, score4k)
        assertEquals(5900, score1080Fast)
        assertEquals(5300, score1080Slow)
        assertEquals(4920, score720)

        assertTrue("4K must outrank 1080p at same latency", score4k > score1080Fast)
        assertTrue("Fast 1080p must outrank slow 1080p", score1080Fast > score1080Slow)
        assertTrue("1080p must outrank 720p within standard latency delta", score1080Fast > score720)
    }

    // =========================================================================
    // 2. Dead Link Purge & Failure Penalty Tests
    // =========================================================================

    @Test
    fun dead_link_failure_penalty_shoves_link_to_bottom() {
        val scoreHealthy720 = GhostScanner.calculateScore(Qualities.P720.value, 150L, isDead = false, httpCode = 200)
        // Dead 4K (HTTP 404): 8000 - 1200 - 100000 = -93200
        val scoreDead4k = GhostScanner.calculateScore(Qualities.P2160.value, 1200L, isDead = true, httpCode = 404)

        assertTrue("Dead 4K score must be deeply negative", scoreDead4k < -90_000)
        assertTrue("Healthy 720p must vastly outrank dead 4K", scoreHealthy720 > scoreDead4k)
    }

    @Test
    fun purge_criteria_detects_http_404_403_and_5xx() {
        val codes = listOf(403, 404, 500, 502, 503)
        for (code in codes) {
            val isDead = code in GhostScanner.DEAD_HTTP_CODES || code >= 500
            val score = GhostScanner.calculateScore(Qualities.P1080.value, 500L, isDead = isDead, httpCode = code)
            assertTrue("HTTP $code must trigger dead status", isDead)
            assertTrue("HTTP $code score must be penalized below 0", score < 0)
        }
    }

    @Test
    fun timeout_exceeding_hard_cap_marks_dead() {
        val rtt = 1600L // Exceeds HARD_TIMEOUT_MS (1500ms)
        val isDead = rtt > GhostScanner.HARD_TIMEOUT_MS
        val score = GhostScanner.calculateScore(Qualities.P1080.value, rtt, isDead = isDead, httpCode = 200)

        assertTrue("RTT exceeding 1500ms must be marked dead", isDead)
        assertTrue("Dead timeout score must reflect failure penalty", score < 0)
    }

    // =========================================================================
    // 3. Mirror Ranking & Promotion Tests
    // =========================================================================

    @Test
    fun rank_extractor_links_promotes_fastest_cdn_mirror() {
        val linkA = createDummyLink("Vidplay", "Vidplay Mirror 1", "https://cdn.vidplay.site/stream/v1.mp4", Qualities.P1080.value)
        val linkB = createDummyLink("Filemoon", "Filemoon Fast CDN", "https://fast.filemoon.sx/stream/v2.mp4", Qualities.P1080.value)
        val linkC = createDummyLink("DeadHoster", "Dead 404 Mirror", "https://dead.hoster.com/stream/v3.mp4", Qualities.P1080.value)
        val linkD = createDummyLink("Streamtape", "Streamtape 720p", "https://cdn.streamtape.com/stream/v4.mp4", Qualities.P720.value)

        // Seed probe results into cache:
        // linkA: 1080p, 650ms healthy
        GhostScanner.putProbeResult(
            linkA.url,
            StreamProbeResult(linkA.url, rttMs = 650L, httpCode = 200, isDead = false, failurePenalty = 0, score = 6000 - 650)
        )
        // linkB: 1080p, 110ms healthy (Fastest mirror!)
        GhostScanner.putProbeResult(
            linkB.url,
            StreamProbeResult(linkB.url, rttMs = 110L, httpCode = 200, isDead = false, failurePenalty = 0, score = 6000 - 110)
        )
        // linkC: 1080p, HTTP 404 dead
        GhostScanner.putProbeResult(
            linkC.url,
            StreamProbeResult(linkC.url, rttMs = 1200L, httpCode = 404, isDead = true, failurePenalty = 100_000, score = 6000 - 1200 - 100_000)
        )
        // linkD: 720p, 90ms healthy
        GhostScanner.putProbeResult(
            linkD.url,
            StreamProbeResult(linkD.url, rttMs = 90L, httpCode = 200, isDead = false, failurePenalty = 0, score = 5000 - 90)
        )

        val unranked = listOf(linkA, linkC, linkB, linkD)
        val ranked = GhostScanner.rankExtractorLinks(unranked)

        // Expected order:
        // #1: linkB (Filemoon 1080p @ 110ms, score 5890)
        // #2: linkA (Vidplay 1080p @ 650ms, score 5350)
        // #3: linkD (Streamtape 720p @ 90ms, score 4910)
        // #4: linkC (Dead 404, score -95200)
        assertEquals("Rank #1 must be fastest 1080p mirror", linkB.url, ranked[0].url)
        assertEquals("Rank #2 must be second 1080p mirror", linkA.url, ranked[1].url)
        assertEquals("Rank #3 must be healthy 720p mirror", linkD.url, ranked[2].url)
        assertEquals("Rank #4 must be dead 404 mirror purged to bottom", linkC.url, ranked[3].url)
        assertTrue("Dead link must be detected by isDead helper", GhostScanner.isDead(linkC.url))
        assertFalse("Healthy link must not be detected as dead", GhostScanner.isDead(linkB.url))
    }

    // =========================================================================
    // 4. In-Memory Cache TTL & Zero-Allocation Hygiene
    // =========================================================================

    @Test
    fun in_memory_probe_cache_returns_instant_cached_result() {
        val url = "https://cdn.example.com/test.mp4"
        val probe = StreamProbeResult(url, rttMs = 120L, httpCode = 200, isDead = false, failurePenalty = 0, score = 5880)

        GhostScanner.putProbeResult(url, probe)
        val cached = GhostScanner.getProbeResult(url)
        assertNotNull(cached)
        assertEquals(120L, cached?.rttMs)
        assertEquals(5880, cached?.score)

        // Expired record (> 5 minutes) must be evicted on retrieval
        GhostScanner.putProbeResult(url, probe, timestampMs = System.currentTimeMillis() - 400_000L)
        val expired = GhostScanner.getProbeResult(url)
        assertNull("Expired probe must be evicted and return null", expired)
    }

    // =========================================================================
    // 5. Provider Health Telemetry Integration
    // =========================================================================

    @Test
    fun provider_health_helper_telemetry_records_success_and_failure() {
        val provider = "TestLiveProvider"
        // Initially UNKNOWN
        assertEquals(ProviderHealthHelper.HealthStatus.UNKNOWN, ProviderHealthHelper.getHealth(provider))

        // Record 5 successes -> ONLINE (100% success rate)
        repeat(5) {
            ProviderHealthHelper.recordResult(provider, true)
        }
        assertEquals(ProviderHealthHelper.HealthStatus.ONLINE, ProviderHealthHelper.getHealth(provider))
        assertTrue(ProviderHealthHelper.isHealthy(provider))
        assertEquals("🟢", ProviderHealthHelper.getHealthBadge(provider))

        // Record 15 failures -> 5/20 = 25% success rate -> DEGRADED
        repeat(15) {
            ProviderHealthHelper.recordResult(provider, false)
        }
        assertEquals(ProviderHealthHelper.HealthStatus.DEGRADED, ProviderHealthHelper.getHealth(provider))
        assertTrue(ProviderHealthHelper.isHealthy(provider))
        assertEquals("🟡", ProviderHealthHelper.getHealthBadge(provider))

        // Record 10 more failures -> drops well below 20% -> OFFLINE
        repeat(10) {
            ProviderHealthHelper.recordResult(provider, false)
        }
        assertEquals(ProviderHealthHelper.HealthStatus.OFFLINE, ProviderHealthHelper.getHealth(provider))
        assertFalse(ProviderHealthHelper.isHealthy(provider))
        assertEquals("🔴", ProviderHealthHelper.getHealthBadge(provider))
    }
}
