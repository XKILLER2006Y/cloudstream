package com.lagradost.cloudstream3.network

import androidx.compose.runtime.Immutable
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKeys
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ProviderHealthHelper
import com.lagradost.cloudstream3.utils.Qualities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class ProviderStatusTier {
    FAST,     // < 450ms (Emerald)
    MEDIUM,   // 450ms - 1200ms (Amber)
    SLOW,     // > 1200ms (Orange)
    DEAD      // Failed / Offline (Rose/Red)
}

@Immutable
data class ProviderHealth(
    val providerName: String = "",
    val latencyMs: Long = -1L,
    val isOnline: Boolean = false,
    val statusTier: ProviderStatusTier = ProviderStatusTier.DEAD,
    val lastTestedMs: Long = 0L,
    val errorMessage: String? = null
)

@Immutable
data class StreamProbeResult(
    val url: String,
    val rttMs: Long,
    val httpCode: Int,
    val isDead: Boolean,
    val failurePenalty: Int,
    val score: Int
)

data class CachedStreamProbe(
    val result: StreamProbeResult,
    val timestampMs: Long
)

object GhostScanner {
    private const val GHOST_SCANNER_FOLDER = "ghost_scanner_health_v1"
    private val healthCache = ConcurrentHashMap<String, ProviderHealth>()

    const val PROBE_TIMEOUT_MS = 2500L
    const val HARD_TIMEOUT_MS = 1500L
    const val HTTP_FAILURE_PENALTY = 100_000
    const val PROBE_CACHE_TTL_MS = 300_000L // 5 minutes
    const val MAX_STREAM_PROBE_CACHE_ENTRIES = 512

    val DEAD_HTTP_CODES = setOf(404, 410)

    private val streamProbeCache = ConcurrentHashMap<String, CachedStreamProbe>()
    private val probeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val probeSemaphore = Semaphore(6)

    init {
        loadPersistedHealth()
    }

    private fun loadPersistedHealth() {
        ioSafe {
            val keys = getKeys(GHOST_SCANNER_FOLDER) ?: return@ioSafe
            for (key in keys) {
                val health = getKey<ProviderHealth>(key) ?: continue
                healthCache[health.providerName] = health
            }
        }
    }

    fun getHealth(providerName: String): ProviderHealth? {
        return healthCache[providerName]
    }

    suspend fun pingProvider(api: MainAPI): ProviderHealth = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val response = try {
                app.get(
                    url = api.mainUrl,
                    timeout = 5000L,
                    verify = true
                )
            } catch (_: javax.net.ssl.SSLException) {
                // If primary SSL verification fails (e.g. self-signed or expired intermediate),
                // fall back to insecureApp before declaring the provider dead
                com.lagradost.cloudstream3.insecureApp.get(
                    url = api.mainUrl,
                    timeout = 5000L,
                    verify = false
                )
            }
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val isSuccess = response.code in 200..399

            val tier = when {
                !isSuccess -> ProviderStatusTier.DEAD
                latency < 450L -> ProviderStatusTier.FAST
                latency < 1200L -> ProviderStatusTier.MEDIUM
                else -> ProviderStatusTier.SLOW
            }

            val health = ProviderHealth(
                providerName = api.name,
                latencyMs = latency,
                isOnline = isSuccess,
                statusTier = tier,
                lastTestedMs = System.currentTimeMillis(),
                errorMessage = if (!isSuccess) "HTTP ${response.code}" else null
            )
            healthCache[api.name] = health
            setKey(GHOST_SCANNER_FOLDER, api.name, health)
            health
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            val health = ProviderHealth(
                providerName = api.name,
                latencyMs = -1L,
                isOnline = false,
                statusTier = ProviderStatusTier.DEAD,
                lastTestedMs = System.currentTimeMillis(),
                errorMessage = t.message ?: t.javaClass.simpleName
            )
            healthCache[api.name] = health
            setKey(GHOST_SCANNER_FOLDER, api.name, health)
            health
        }
    }

    suspend fun scanAll(
        apis: List<MainAPI>,
        onProgress: ((current: Int, total: Int, health: ProviderHealth) -> Unit)? = null
    ): Map<String, ProviderHealth> = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(4)
        val completed = AtomicInteger(0)
        val total = apis.size

        apis.map { api ->
            async {
                val health = semaphore.withPermit {
                    pingProvider(api)
                }
                val count = completed.incrementAndGet()
                if (onProgress != null) {
                    withContext(Dispatchers.Main) {
                        onProgress.invoke(count, total, health)
                    }
                }
                health
            }
        }.awaitAll()

        healthCache
    }

    fun sortApis(apis: List<MainAPI>): List<MainAPI> {
        return apis.sortedWith(
            compareBy<MainAPI> { api ->
                val health = healthCache[api.name]
                when (health?.statusTier) {
                    ProviderStatusTier.FAST -> 0
                    ProviderStatusTier.MEDIUM -> 1
                    ProviderStatusTier.SLOW -> 2
                    null -> 3
                    ProviderStatusTier.DEAD -> 4
                }
            }.thenBy { api ->
                healthCache[api.name]?.latencyMs ?: Long.MAX_VALUE
            }
        )
    }

    fun sortRepos(repos: List<APIRepository>): List<APIRepository> {
        return repos.sortedWith(
            compareBy<APIRepository> { repo ->
                val health = healthCache[repo.name]
                when (health?.statusTier) {
                    ProviderStatusTier.FAST -> 0
                    ProviderStatusTier.MEDIUM -> 1
                    ProviderStatusTier.SLOW -> 2
                    null -> 3
                    ProviderStatusTier.DEAD -> 4
                }
            }.thenBy { repo ->
                healthCache[repo.name]?.latencyMs ?: Long.MAX_VALUE
            }
        )
    }

    fun getResolutionWeight(quality: Int?): Int {
        return when (quality) {
            Qualities.P2160.value -> 8
            Qualities.P1440.value -> 7
            Qualities.P1080.value -> 6
            Qualities.P720.value -> 5
            Qualities.P480.value -> 4
            Qualities.P360.value -> 3
            Qualities.P240.value -> 2
            Qualities.P144.value -> 1
            Qualities.Unknown.value -> 4
            null -> 4
            else -> when {
                quality >= 2160 -> 8
                quality >= 1440 -> 7
                quality >= 1080 -> 6
                quality >= 720 -> 5
                quality >= 480 -> 4
                quality >= 360 -> 3
                quality >= 240 -> 2
                else -> 1
            }
        }
    }

    /**
     * Compute Composite Quality Score:
     * Score = Resolution Weight * 1000 - RTT (ms) - (HTTP Failure Penalty)
     */
    fun calculateScore(quality: Int?, rttMs: Long, isDead: Boolean, httpCode: Int): Int {
        val resolutionWeight = getResolutionWeight(quality)
        val penalty = when {
            isDead -> HTTP_FAILURE_PENALTY
            httpCode in 200..399 -> 0
            httpCode == -1 -> 500 // Soft penalty for network error/timeout
            httpCode == 403 -> 1_000 // Soft penalty for access restricted probe
            else -> 1_500 // Soft penalty for 5xx/other non-200 codes
        }
        val safeRtt = if (rttMs > 0) rttMs.coerceAtMost(HARD_TIMEOUT_MS).toInt() else 1200
        return (resolutionWeight * 1000) - safeRtt - penalty
    }

    fun getProbeResult(url: String?): StreamProbeResult? {
        if (url.isNullOrBlank()) return null
        val cached = streamProbeCache[url] ?: return null
        if (System.currentTimeMillis() - cached.timestampMs > PROBE_CACHE_TTL_MS) {
            streamProbeCache.remove(url)
            return null
        }
        return cached.result
    }

    fun isDead(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return getProbeResult(url)?.isDead == true
    }

    fun getProbeScore(link: ExtractorLink?): Int {
        if (link == null) return calculateScore(null, 0L, false, 200)
        val cached = getProbeResult(link.url)
        return cached?.score ?: calculateScore(link.quality, 500L, false, 200)
    }

    fun putProbeResult(url: String, result: StreamProbeResult, timestampMs: Long = System.currentTimeMillis()) {
        if (streamProbeCache.size > MAX_STREAM_PROBE_CACHE_ENTRIES) {
            val now = System.currentTimeMillis()
            val iterator = streamProbeCache.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (now - entry.value.timestampMs > PROBE_CACHE_TTL_MS) {
                    iterator.remove()
                }
            }
            if (streamProbeCache.size > MAX_STREAM_PROBE_CACHE_ENTRIES) {
                streamProbeCache.clear()
            }
        }
        streamProbeCache[url] = CachedStreamProbe(result, timestampMs)
    }

    fun clearProbeCache() {
        streamProbeCache.clear()
    }

    @Volatile
    private var sharedProbeClient: OkHttpClient? = null

    private fun getProbeClient(): OkHttpClient {
        var client = sharedProbeClient
        if (client == null) {
            synchronized(this) {
                client = sharedProbeClient
                if (client == null) {
                    val base = try { app.baseClient } catch (_: Throwable) { null }
                    val builder = base?.newBuilder() ?: OkHttpClient.Builder()
                    client = builder
                        .connectTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                        .readTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                        .callTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                        .followRedirects(true)
                        .followSslRedirects(true)
                        .retryOnConnectionFailure(true)
                        .connectionPool(sharedConnectionPool)
                        .connectionSpecs(
                            listOf(
                                okhttp3.ConnectionSpec.MODERN_TLS,
                                okhttp3.ConnectionSpec.COMPATIBLE_TLS,
                                okhttp3.ConnectionSpec.CLEARTEXT
                            )
                        )
                        .build()
                    sharedProbeClient = client
                }
            }
        }
        return client!!
    }

    suspend fun probeUrl(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        quality: Int? = null,
        source: String? = null,
        client: OkHttpClient? = null
    ): StreamProbeResult = withContext(Dispatchers.IO) {
        if (url.isBlank()) {
            return@withContext StreamProbeResult(
                url = url,
                rttMs = -1L,
                httpCode = -1,
                isDead = true,
                failurePenalty = HTTP_FAILURE_PENALTY,
                score = calculateScore(quality, -1L, true, -1)
            )
        }

        val cached = getProbeResult(url)
        if (cached != null) return@withContext cached

        val okClient = client ?: getProbeClient()
        val startNano = System.nanoTime()

        val probeResult = try {
            val userAgent = headers.entries.find {
                it.key.equals("User-Agent", ignoreCase = true)
            }?.value ?: com.lagradost.cloudstream3.USER_AGENT

            val headReqBuilder = Request.Builder().url(url).head()
            headReqBuilder.header("User-Agent", userAgent)
            headers.forEach { (k, v) -> headReqBuilder.header(k, v) }
            if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                headReqBuilder.header("Referer", referer)
            }

            var response = okClient.newCall(headReqBuilder.build()).execute()
            var code = response.code
            response.close()

            // 405 Method Not Allowed, 400 Bad Request, 403 Forbidden, or 416 Range Not Satisfiable fallback
            if (code == 405 || code == 400 || code == 403 || code == 416) {
                // 1. Attempt byte-range request first
                val getRangeBuilder = Request.Builder()
                    .url(url)
                    .get()
                    .header("User-Agent", userAgent)
                    .header("Range", "bytes=0-1024")
                headers.forEach { (k, v) -> getRangeBuilder.header(k, v) }
                if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                    getRangeBuilder.header("Referer", referer)
                }
                try {
                    val getResponse = okClient.newCall(getRangeBuilder.build()).execute()
                    code = getResponse.code
                    getResponse.close()
                } catch (_: Exception) {
                    // Retain HEAD code on GET error
                }

                // 2. If code is still 400, 403, 405, or 416 (CDNs rejecting Range headers on playlists),
                // fallback to lightweight standard GET without Range header
                if (code == 405 || code == 400 || code == 403 || code == 416) {
                    val fullGetBuilder = Request.Builder()
                        .url(url)
                        .get()
                        .header("User-Agent", userAgent)
                    headers.forEach { (k, v) -> fullGetBuilder.header(k, v) }
                    if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                        fullGetBuilder.header("Referer", referer)
                    }
                    try {
                        val getResponse = okClient.newCall(fullGetBuilder.build()).execute()
                        code = getResponse.code
                        getResponse.close()
                    } catch (_: Exception) {
                        // Retain previous code on error
                    }
                }
            }

            val rttMs = ((System.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(1L)
            // Zero false positives: Only true resource-missing codes (404, 410) mark isDead.
            // 403 (Cloudflare/CDN anti-hotlink), 5xx (transient backend), and timeouts are NOT marked dead.
            val isDead = code in DEAD_HTTP_CODES
            val penalty = if (isDead) HTTP_FAILURE_PENALTY else 0
            val score = calculateScore(quality, rttMs, isDead, code)

            StreamProbeResult(
                url = url,
                rttMs = rttMs,
                httpCode = code,
                isDead = isDead,
                failurePenalty = penalty,
                score = score
            )
        } catch (e: Exception) {
            val rttMs = ((System.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(1L)
            val isTimeout = e is java.net.SocketTimeoutException || e is java.io.InterruptedIOException
            // Zero false positives: probe network/TLS exceptions or timeouts never label stream dead
            val isDead = false
            val penalty = if (isDead) HTTP_FAILURE_PENALTY else 0
            val score = calculateScore(quality, rttMs, isDead, -1)

            StreamProbeResult(
                url = url,
                rttMs = rttMs,
                httpCode = -1,
                isDead = isDead,
                failurePenalty = penalty,
                score = score
            )
        }

        if (!source.isNullOrBlank()) {
            ProviderHealthHelper.recordResult(source, !probeResult.isDead)
        }

        streamProbeCache[url] = CachedStreamProbe(probeResult, System.currentTimeMillis())
        probeResult
    }

    fun probeLinkAsync(
        link: ExtractorLink,
        onComplete: ((StreamProbeResult) -> Unit)? = null
    ) {
        if (link.url.isBlank()) return
        probeScope.launch {
            probeSemaphore.withPermit {
                val res = probeUrl(
                    url = link.url,
                    headers = link.getAllHeaders(),
                    referer = link.referer,
                    quality = link.quality,
                    source = link.source
                )
                onComplete?.invoke(res)
            }
        }
    }

    fun rankExtractorLinks(links: List<ExtractorLink>): List<ExtractorLink> {
        return links.sortedWith(
            compareByDescending<ExtractorLink> { link ->
                val probe = getProbeResult(link.url)
                if (probe?.isDead == true) {
                    -1_000_000 + probe.score
                } else {
                    probe?.score ?: calculateScore(link.quality, 500L, false, 200)
                }
            }.thenBy { link ->
                getProbeResult(link.url)?.rttMs ?: Long.MAX_VALUE
            }
        )
    }

    /**
     * Unified, human-readable source & stream formatter with hoster, protocol, multi-audio, and latency telemetry.
     */
    fun formatExtractorLink(link: ExtractorLink?, uri: Any? = null): String {
        if (link == null && uri == null) return "Unknown Source"
        val sourceHoster = link?.source?.trim()?.takeIf { it.isNotBlank() }
        val rawName = link?.name?.trim()?.takeIf { it.isNotBlank() }
            ?: uri?.toString()
            ?: "Stream"

        // Prefix hoster if distinct from stream title
        val title = if (sourceHoster != null && !rawName.contains(sourceHoster, ignoreCase = true)) {
            "$sourceHoster • $rawName"
        } else {
            rawName
        }

        val qualityStr = Qualities.getStringByInt(link?.quality).trim()
        val qualityPart = if (qualityStr.isNotBlank() && !title.contains(qualityStr, ignoreCase = true)) " $qualityStr" else ""

        // Stream protocol tag
        val formatTag = when {
            link?.isM3u8 == true -> " [HLS]"
            link?.isDash == true -> " [DASH]"
            else -> ""
        }

        // Multi-audio track indicator
        val audioTag = if (!link?.audioTracks.isNullOrEmpty()) {
            " [${link.audioTracks.size} Audio]"
        } else ""

        // Telemetry badge
        val probe = getProbeResult(link?.url)
        val badge = when {
            link?.url.isNullOrBlank() -> ""
            probe == null -> " [⏳]"
            probe.isDead -> " [DEAD 🔴]"
            probe.rttMs < 450L -> " [⚡ ${probe.rttMs}ms 🟢]"
            probe.rttMs < 1200L -> " [${probe.rttMs}ms 🟡]"
            else -> " [${probe.rttMs}ms 🟠]"
        }

        return "$title$qualityPart$formatTag$audioTag$badge".trim()
    }
}
