package com.lagradost.cloudstream3.network

import androidx.compose.runtime.Immutable
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKeys
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.USER_AGENT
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
    FAST,     // < 1200ms (Ultra Fast / CDN)
    MEDIUM,   // 1200ms - 4500ms (Healthy Scraper / Normal)
    SLOW,     // 4501ms - 8000ms (High Latency Mirror)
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

    const val PROBE_TIMEOUT_MS = 3000L
    const val HARD_TIMEOUT_MS = 3000L
    const val HTTP_FAILURE_PENALTY = 100_000
    const val PROBE_CACHE_TTL_MS = 300_000L // 5 minutes
    const val MAX_PROBE_BANDWIDTH_BYTES = 32 * 1024 // 32 KB per link
    private const val MAX_PROBE_CACHE_SIZE = 500

    val DEAD_HTTP_CODES = setOf(401, 403, 404, 410, 415, 500, 502, 504)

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
                if (health.isOnline && health.statusTier != ProviderStatusTier.DEAD) {
                    healthCache[health.providerName] = health
                } else {
                    removeKey(key)
                }
            }
        }
    }

    fun getHealth(providerName: String): ProviderHealth? {
        return healthCache[providerName]
    }

    suspend fun pingProvider(api: MainAPI): ProviderHealth = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val response = app.get(
                url = api.mainUrl,
                timeout = 8000L,
                verify = false
            )
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val isSuccess = response.code in 200..399
            val isCloudflareGated = response.code in setOf(401, 403, 405, 429, 503)

            val tier = when {
                !isSuccess && !isCloudflareGated -> ProviderStatusTier.DEAD
                isCloudflareGated -> ProviderStatusTier.SLOW
                latency < 1200L -> ProviderStatusTier.FAST
                latency < 4500L -> ProviderStatusTier.MEDIUM
                else -> ProviderStatusTier.SLOW
            }

            val health = ProviderHealth(
                providerName = api.name,
                latencyMs = latency,
                isOnline = isSuccess || isCloudflareGated,
                statusTier = tier,
                lastTestedMs = System.currentTimeMillis(),
                errorMessage = when {
                    isCloudflareGated -> "Cloudflare/anti-bot challenge (HTTP ${response.code})"
                    !isSuccess -> "HTTP ${response.code}"
                    else -> null
                }
            )
            healthCache[api.name] = health
            // Only persist verified online health to disk; purge dead providers immediately
            if (isSuccess) {
                setKey(GHOST_SCANNER_FOLDER, api.name, health)
            } else if (tier == ProviderStatusTier.DEAD) {
                removeKey(GHOST_SCANNER_FOLDER, api.name)
            }
            health
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            val isTerminal = t is java.net.UnknownHostException ||
                    t is java.net.ConnectException ||
                    t is java.net.NoRouteToHostException ||
                    t is javax.net.ssl.SSLHandshakeException ||
                    t is javax.net.ssl.SSLException
            val health = ProviderHealth(
                providerName = api.name,
                latencyMs = -1L,
                isOnline = !isTerminal,
                statusTier = if (isTerminal) ProviderStatusTier.DEAD else ProviderStatusTier.SLOW,
                lastTestedMs = System.currentTimeMillis(),
                errorMessage = t.message ?: t.javaClass.simpleName
            )
            healthCache[api.name] = health
            if (isTerminal) {
                removeKey(GHOST_SCANNER_FOLDER, api.name)
            }
            health
        }
    }

    fun recordSearchLatency(providerName: String, latencyMs: Long, isSuccess: Boolean) {
        if (!isSuccess) {
            // A search query failure is query-dependent (empty results, timeout, or rate limit for that specific query).
            // It MUST NOT mark the provider permanently DEAD or write DEAD to disk!
            val existing = healthCache[providerName]
            if (existing != null && existing.isOnline) {
                // Keep existing online status with transient miss note
                val degraded = existing.copy(
                    lastTestedMs = System.currentTimeMillis(),
                    errorMessage = "Transient search miss"
                )
                healthCache[providerName] = degraded
            } else {
                val transientHealth = ProviderHealth(
                    providerName = providerName,
                    latencyMs = latencyMs,
                    isOnline = false,
                    statusTier = ProviderStatusTier.SLOW, // Treat as SLOW instead of DEAD!
                    lastTestedMs = System.currentTimeMillis(),
                    errorMessage = "Transient search miss"
                )
                healthCache[providerName] = transientHealth
            }
            return
        }

        val tier = when {
            latencyMs < 1200L -> ProviderStatusTier.FAST
            latencyMs < 4500L -> ProviderStatusTier.MEDIUM
            else -> ProviderStatusTier.SLOW
        }
        val health = ProviderHealth(
            providerName = providerName,
            latencyMs = latencyMs,
            isOnline = true,
            statusTier = tier,
            lastTestedMs = System.currentTimeMillis(),
            errorMessage = null
        )
        healthCache[providerName] = health
        setKey(GHOST_SCANNER_FOLDER, providerName, health)
    }

    /**
     * Clears transient search misses so that providers marked unhealthy or missing
     * in one search query automatically regenerate and get a clean slate in the next search.
     */
    fun regenerateForNewSearch() {
        healthCache.forEach { (name, health) ->
            if (health.errorMessage?.contains("search", ignoreCase = true) == true ||
                health.statusTier == ProviderStatusTier.DEAD
            ) {
                val saved = getKey<ProviderHealth>(GHOST_SCANNER_FOLDER, name)
                if (saved != null && saved.isOnline) {
                    healthCache[name] = saved
                } else if (health.errorMessage?.contains("search", ignoreCase = true) == true) {
                    healthCache.remove(name)
                }
            }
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
        val snapshots = apis.associateWith { api ->
            val health = healthCache[api.name]
            val tier = when (health?.statusTier) {
                ProviderStatusTier.FAST -> 0
                ProviderStatusTier.MEDIUM -> 1
                null -> 1
                ProviderStatusTier.SLOW -> 2
                ProviderStatusTier.DEAD -> 3
            }
            val latency = health?.latencyMs?.takeIf { it >= 0L } ?: Long.MAX_VALUE
            tier to latency
        }
        return apis.sortedWith(
            compareBy<MainAPI> { snapshots.getValue(it).first }
                .thenBy { snapshots.getValue(it).second }
        )
    }

    fun sortRepos(repos: List<APIRepository>): List<APIRepository> {
        val snapshots = repos.associateWith { repo ->
            val health = healthCache[repo.name]
            val tier = when (health?.statusTier) {
                ProviderStatusTier.FAST -> 0
                ProviderStatusTier.MEDIUM -> 1
                null -> 1
                ProviderStatusTier.SLOW -> 2
                ProviderStatusTier.DEAD -> 3
            }
            val latency = health?.latencyMs?.takeIf { it >= 0L } ?: Long.MAX_VALUE
            tier to latency
        }
        return repos.sortedWith(
            compareBy<APIRepository> { snapshots.getValue(it).first }
                .thenBy { snapshots.getValue(it).second }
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
        val penalty = if (isDead) HTTP_FAILURE_PENALTY else 0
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
        if (streamProbeCache.size >= MAX_PROBE_CACHE_SIZE) {
            val now = System.currentTimeMillis()
            streamProbeCache.entries.removeIf { now - it.value.timestampMs > PROBE_CACHE_TTL_MS }
            if (streamProbeCache.size >= MAX_PROBE_CACHE_SIZE) {
                val oldestKey = streamProbeCache.keys().asSequence().firstOrNull()
                if (oldestKey != null) streamProbeCache.remove(oldestKey)
            }
        }
        streamProbeCache[url] = CachedStreamProbe(result, timestampMs)
    }

    fun clearProbeCache() {
        streamProbeCache.clear()
    }

    var testClient: OkHttpClient? = null

    private fun getProbeClient(): OkHttpClient {
        testClient?.let { return it }
        return try {
            app.baseClient.newBuilder()
                .connectTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .callTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        } catch (_: Throwable) {
            OkHttpClient.Builder()
                .connectTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .callTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .build()
        }
    }

    private fun isDirectMedia(url: String, contentType: String?): Boolean {
        val lowerUrl = url.substringBefore('?').lowercase()
        val lowerType = contentType?.lowercase() ?: ""
        return lowerUrl.endsWith(".mp4") || lowerUrl.endsWith(".mkv") || lowerUrl.endsWith(".webm") ||
                lowerUrl.endsWith(".avi") || lowerUrl.endsWith(".mov") ||
                lowerType.startsWith("video/") || lowerType.contains("application/octet-stream")
    }

    private fun isHls(url: String, contentType: String?): Boolean {
        val lowerUrl = url.substringBefore('?').lowercase()
        val lowerType = contentType?.lowercase() ?: ""
        return lowerUrl.endsWith(".m3u8") ||
                lowerType.contains("application/x-mpegurl") ||
                lowerType.contains("application/vnd.apple.mpegurl") ||
                lowerType.contains("audio/x-mpegurl")
    }

    fun resolveUri(base: String, ref: String): String {
        return try {
            val baseUri = java.net.URI(base)
            baseUri.resolve(ref).toString()
        } catch (_: Throwable) {
            if (ref.startsWith("http://") || ref.startsWith("https://")) {
                ref
            } else {
                val lastSlash = base.lastIndexOf('/')
                if (lastSlash != -1) base.substring(0, lastSlash + 1) + ref else ref
            }
        }
    }

    fun validateMediaBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val textHeader = String(bytes.take(128).toByteArray(), Charsets.UTF_8).lowercase().trimStart()
        if (textHeader.startsWith("<!doctype") ||
            textHeader.startsWith("<html") ||
            textHeader.startsWith("{\"error\"") ||
            textHeader.startsWith("{\"message\"")
        ) {
            return false
        }

        // MP4 / fragmented MP4: bytes 4..7 contain "ftyp" or "styp"
        if (bytes.size >= 8) {
            val boxType = String(bytes.copyOfRange(4, 8), Charsets.US_ASCII)
            if (boxType == "ftyp" || boxType == "styp" || boxType == "moov") {
                return true
            }
        }

        // MKV / WebM EBML check: starts with 0x1A, 0x45, 0xDF, 0xA3
        if (bytes.size >= 4) {
            if (bytes[0] == 0x1A.toByte() &&
                bytes[1] == 0x45.toByte() &&
                bytes[2] == 0xDF.toByte() &&
                bytes[3] == 0xA3.toByte()
            ) {
                return true
            }
        }

        // MPEG-TS sync byte check
        if (bytes[0] == 0x47.toByte()) {
            return true
        }

        // AVI RIFF check
        if (bytes.size >= 12 && String(bytes.copyOfRange(0, 4), Charsets.US_ASCII) == "RIFF") {
            return true
        }

        return false
    }

    private fun readUpTo(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val buf = ByteArray(maxBytes)
        var offset = 0
        while (offset < maxBytes) {
            val read = stream.read(buf, offset, maxBytes - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == maxBytes) buf else buf.copyOf(offset)
    }

    fun validateHlsStream(
        url: String,
        headers: Map<String, String>,
        referer: String?,
        okClient: OkHttpClient
    ): Boolean {
        try {
            // 1. Fetch manifest body (capped at 16 KB)
            val reqBuilder = Request.Builder().url(url).get().header("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                reqBuilder.header("Referer", referer)
            }
            val bytes = okClient.newCall(reqBuilder.build()).execute().use { res ->
                if (res.code !in 200..299) {
                    return false
                }
                readUpTo(res.body.byteStream(), 16384)
            }

            if (bytes.isEmpty()) return false
            val text = String(bytes, Charsets.UTF_8).trim()
            if (!text.contains("#EXTM3U") && !text.contains("#EXT")) {
                return false
            }
            if (text.startsWith("<!DOCTYPE", ignoreCase = true) || text.startsWith("<html", ignoreCase = true) || text.startsWith("{\"error\"", ignoreCase = true)) {
                return false
            }

            var mediaPlaylistUrl = url
            var mediaPlaylistText = text

            // Master Playlist check: contains #EXT-X-STREAM-INF
            if (text.contains("#EXT-X-STREAM-INF")) {
                var bestBandwidth = -1L
                var bestUri: String? = null
                val lines = text.lines()
                for (i in lines.indices) {
                    val line = lines[i].trim()
                    if (line.startsWith("#EXT-X-STREAM-INF")) {
                        val bwMatch = Regex("""BANDWIDTH=(\d+)""").find(line)
                        val bw = bwMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                        for (j in (i + 1) until lines.size) {
                            val nextLine = lines[j].trim()
                            if (nextLine.isNotEmpty() && !nextLine.startsWith("#")) {
                                if (bw > bestBandwidth || bestUri == null) {
                                    bestBandwidth = bw
                                    bestUri = nextLine
                                }
                                break
                            }
                        }
                    }
                }

                if (bestUri == null) return false
                mediaPlaylistUrl = resolveUri(url, bestUri)

                // Fetch media playlist (capped at 16 KB)
                val childReq = Request.Builder().url(mediaPlaylistUrl).get().header("User-Agent", USER_AGENT)
                headers.forEach { (k, v) -> childReq.header(k, v) }
                if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                    childReq.header("Referer", referer)
                }
                val childBytes = okClient.newCall(childReq.build()).execute().use { childRes ->
                    if (childRes.code !in 200..299) {
                        return false
                    }
                    readUpTo(childRes.body.byteStream(), 16384)
                }
                mediaPlaylistText = String(childBytes, Charsets.UTF_8).trim()
                if (!mediaPlaylistText.contains("#EXT")) return false
            }

            // Media Playlist check: find first segment URI after #EXTINF
            var segmentUri: String? = null
            val mediaLines = mediaPlaylistText.lines()
            for (i in mediaLines.indices) {
                val line = mediaLines[i].trim()
                if (line.startsWith("#EXTINF")) {
                    for (j in (i + 1) until mediaLines.size) {
                        val nextLine = mediaLines[j].trim()
                        if (nextLine.isNotEmpty() && !nextLine.startsWith("#")) {
                            segmentUri = nextLine
                            break
                        }
                    }
                    if (segmentUri != null) break
                }
            }

            if (segmentUri == null) return false
            val resolvedSegmentUrl = resolveUri(mediaPlaylistUrl, segmentUri)

            // Segment probe: GET with Range: bytes=0-512 (not HEAD)
            val segReq = Request.Builder()
                .url(resolvedSegmentUrl)
                .get()
                .header("User-Agent", USER_AGENT)
                .header("Range", "bytes=0-512")
            headers.forEach { (k, v) -> segReq.header(k, v) }
            if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                segReq.header("Referer", referer)
            }
            val segBytes = okClient.newCall(segReq.build()).execute().use { segRes ->
                val segCode = segRes.code
                if (segCode !in 200..206) {
                    return false
                }
                readUpTo(segRes.body.byteStream(), 512)
            }

            if (segBytes.isEmpty()) return false

            val isTs = segBytes[0] == 0x47.toByte()
            val isFmp4 = segBytes.size >= 8 && (
                String(segBytes.copyOfRange(4, 8), Charsets.US_ASCII) == "ftyp" ||
                String(segBytes.copyOfRange(4, 8), Charsets.US_ASCII) == "styp"
            )

            return isTs || isFmp4
        } catch (_: Throwable) {
            return false
        }
    }

    suspend fun probeUrl(link: ExtractorLink): StreamProbeResult =
        probeUrl(link.url, link.headers, link.referer, link.quality, link.source)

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
            val headReqBuilder = Request.Builder().url(url).head()
            headReqBuilder.header("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> headReqBuilder.header(k, v) }
            if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                headReqBuilder.header("Referer", referer)
            }

            var (code, contentType) = okClient.newCall(headReqBuilder.build()).execute().use { response ->
                response.code to response.header("Content-Type")?.lowercase()
            }

            val isHlsStream = isHls(url, contentType)
            val isDirectMediaStream = isDirectMedia(url, contentType)
            var isHtmlPayload = contentType?.contains("text/html") == true
            var isDead = code in DEAD_HTTP_CODES

            if (isHlsStream && (!isDead || code == 403)) {
                val hlsValid = validateHlsStream(url, headers, referer, okClient)
                if (!hlsValid) {
                    isDead = true
                    code = 415
                } else {
                    isDead = false
                    code = 200
                }
            } else if ((!isDead && (isDirectMediaStream || isHtmlPayload || code == 405 || code == 400)) || code == 403) {
                val getReqBuilder = Request.Builder()
                    .url(url)
                    .get()
                    .header("User-Agent", USER_AGENT)
                    .header("Range", "bytes=0-2048")
                headers.forEach { (k, v) -> getReqBuilder.header(k, v) }
                if (!referer.isNullOrBlank() && !headers.containsKey("referer") && !headers.containsKey("Referer")) {
                    getReqBuilder.header("Referer", referer)
                }
                val (getCode, getContentType, peekBytes) = okClient.newCall(getReqBuilder.build()).execute().use { getResponse ->
                    val bytes = try {
                        readUpTo(getResponse.body.byteStream(), 2048)
                    } catch (_: Throwable) {
                        ByteArray(0)
                    }
                    Triple(getResponse.code, getResponse.header("Content-Type")?.lowercase(), bytes)
                }
                code = getCode
                contentType = getContentType

                isDead = false

                val peekText = String(peekBytes.take(256).toByteArray(), Charsets.UTF_8).lowercase().trimStart()
                isHtmlPayload = contentType?.contains("text/html") == true ||
                        peekText.startsWith("<!doctype") ||
                        peekText.startsWith("<html") ||
                        peekText.startsWith("{\"error\"") ||
                        peekText.startsWith("{\"message\"")

                if (code in DEAD_HTTP_CODES || isHtmlPayload || peekBytes.isEmpty()) {
                    isDead = true
                    if (isHtmlPayload || peekBytes.isEmpty()) code = 415
                } else if (isDirectMediaStream) {
                    val mediaValid = validateMediaBytes(peekBytes)
                    if (!mediaValid) {
                        isDead = true
                        code = 415
                    }
                }
            } else if (code in DEAD_HTTP_CODES) {
                isDead = true
            }

            val rttMs = ((System.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(1L)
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
            if (e is CancellationException) throw e
            val rttMs = ((System.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(1L)
            val isTerminalNetworkFailure = e is java.net.UnknownHostException ||
                    e is java.net.ConnectException ||
                    e is java.net.NoRouteToHostException

            val isDead = isTerminalNetworkFailure
            val penalty = if (isDead) HTTP_FAILURE_PENALTY else (HTTP_FAILURE_PENALTY / 2)
            val simulatedRtt = if (isDead) 5000L else 2500L
            val simulatedCode = if (isDead) 504 else -1
            val score = calculateScore(quality, simulatedRtt, isDead, simulatedCode)

            StreamProbeResult(
                url = url,
                rttMs = -1L,
                httpCode = simulatedCode,
                isDead = isDead,
                failurePenalty = penalty,
                score = score
            )
        }

        putProbeResult(url, probeResult)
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
        val snapshots = links.associateWith { link ->
            val probe = getProbeResult(link.url)
            val primary = if (probe?.isDead == true) {
                -1_000_000 + probe.score
            } else if (probe != null && probe.httpCode in 200..399) {
                probe.score
            } else {
                calculateScore(link.quality, 500L, false, 200)
            }
            val rtt = probe?.rttMs?.takeIf { it >= 0L } ?: Long.MAX_VALUE
            primary to rtt
        }
        return links.sortedWith(
            compareByDescending<ExtractorLink> { snapshots.getValue(it).first }
                .thenBy { snapshots.getValue(it).second }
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
            probe.httpCode !in 200..399 && probe.rttMs <= 0 -> ""
            probe.rttMs in 1L..599L -> " [⚡ ${probe.rttMs}ms 🟢]"
            probe.rttMs in 600L..1799L -> " [${probe.rttMs}ms 🟢]"
            probe.rttMs in 1800L..3499L -> " [${probe.rttMs}ms 🟡]"
            probe.rttMs >= 3500L -> " [${probe.rttMs}ms 🟠]"
            else -> ""
        }

        return "$title$qualityPart$formatTag$audioTag$badge".trim()
    }
}
