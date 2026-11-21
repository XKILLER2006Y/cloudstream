package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.network.ProviderStatusTier
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object ProviderHealthHelper {
    enum class HealthStatus {
        ONLINE,    // 🟢 >= 60% success rate or FAST/MEDIUM tier
        DEGRADED,  // 🟡 20% to 59% success rate or SLOW tier
        OFFLINE,   // 🔴 < 20% success rate or DEAD tier
        UNKNOWN    // No data yet
    }

    private data class HealthRecord(
        val searchSuccesses: AtomicInteger = AtomicInteger(0),
        val searchFailures: AtomicInteger = AtomicInteger(0),
        val playbackSuccesses: AtomicInteger = AtomicInteger(0),
        val playbackFailures: AtomicInteger = AtomicInteger(0),
        var lastSearchSession: Int = 0,
        var lastUpdatedMs: Long = System.currentTimeMillis()
    ) {
        val successes: Int get() = searchSuccesses.get() + playbackSuccesses.get()
        val failures: Int get() = searchFailures.get() + playbackFailures.get()
    }

    private val healthMap = ConcurrentHashMap<String, HealthRecord>()
    private val searchSessionCounter = AtomicInteger(1)

    /**
     * Called whenever a new search query begins.
     * Applies exponential decay to historical search failures rather than wiping them.
     * Historical playback failures are NEVER erased across search sessions.
     */
    fun onNewSearchStarted() {
        val newSession = searchSessionCounter.incrementAndGet()
        healthMap.forEach { (_, record) ->
            // Decay transient search failures by 0.75 across search sessions; do NOT wipe
            record.searchFailures.set((record.searchFailures.get() * 0.75).toInt())
            record.lastSearchSession = newSession
            record.lastUpdatedMs = System.currentTimeMillis()
        }
    }

    fun recordResult(apiName: String?, success: Boolean, isPlayback: Boolean = false) {
        if (apiName.isNullOrBlank()) return
        val currentSession = searchSessionCounter.get()
        val record = healthMap.getOrPut(apiName) {
            HealthRecord(lastSearchSession = currentSession)
        }

        record.lastSearchSession = currentSession
        record.lastUpdatedMs = System.currentTimeMillis()

        if (isPlayback) {
            if (success) {
                record.playbackSuccesses.incrementAndGet()
            } else {
                record.playbackFailures.incrementAndGet()
            }
            // Rolling window for playback attempts (max 20) with exponential decay
            val playTotal = record.playbackSuccesses.get() + record.playbackFailures.get()
            if (playTotal > 20) {
                record.playbackSuccesses.set((record.playbackSuccesses.get() * 0.75).toInt())
                record.playbackFailures.set((record.playbackFailures.get() * 0.75).toInt())
            }
        } else {
            if (success) {
                record.searchSuccesses.incrementAndGet()
            } else {
                record.searchFailures.incrementAndGet()
            }
            // Rolling window for search attempts (max 20) with exponential decay
            val searchTotal = record.searchSuccesses.get() + record.searchFailures.get()
            if (searchTotal > 20) {
                record.searchSuccesses.set((record.searchSuccesses.get() * 0.75).toInt())
                record.searchFailures.set((record.searchFailures.get() * 0.75).toInt())
            }
        }
        // Failure count is NOT erased to 0 on success. Historical playback failures persist.
    }

    fun getHealth(apiName: String?): HealthStatus {
        if (apiName.isNullOrBlank()) return HealthStatus.UNKNOWN
        val record = healthMap[apiName]
        if (record != null) {
            val playSucc = record.playbackSuccesses.get()
            val playFail = record.playbackFailures.get()
            val playTotal = playSucc + playFail

            // Decoupled Playback Health Gate:
            // If playbackFailures >= 3 and playback success rate is below 30%,
            // force status to DEGRADED (🟡) or OFFLINE (🔴) regardless of search API speed!
            if (playFail >= 3) {
                val playRate = if (playTotal > 0) playSucc.toFloat() / playTotal else 0f
                if (playRate < 0.30f) {
                    return if (playSucc == 0 || playRate < 0.15f) HealthStatus.OFFLINE else HealthStatus.DEGRADED
                }
            }

            val succ = record.successes
            val fail = record.failures
            val total = succ + fail
            if (total >= 2) {
                val rate = succ.toFloat() / total
                return when {
                    rate >= 0.50f -> HealthStatus.ONLINE
                    rate >= 0.20f -> HealthStatus.DEGRADED
                    else -> HealthStatus.OFFLINE
                }
            } else if (succ > 0) {
                return HealthStatus.ONLINE
            }
        }
        // Fallback to GhostScanner's persisted or active provider health cache
        val ghost = GhostScanner.getHealth(apiName)
        if (ghost != null) {
            if (!ghost.isOnline || ghost.statusTier == ProviderStatusTier.DEAD) {
                return HealthStatus.OFFLINE
            }
            return when (ghost.statusTier) {
                ProviderStatusTier.FAST, ProviderStatusTier.MEDIUM -> HealthStatus.ONLINE
                ProviderStatusTier.SLOW -> HealthStatus.DEGRADED
                ProviderStatusTier.DEAD -> HealthStatus.OFFLINE
            }
        }
        return HealthStatus.UNKNOWN
    }

    fun isHealthy(apiName: String?): Boolean {
        return getHealth(apiName) != HealthStatus.OFFLINE
    }

    fun getHealthBadge(apiName: String?): String {
        return when (getHealth(apiName)) {
            HealthStatus.ONLINE -> "🟢"
            HealthStatus.DEGRADED -> "🟡"
            HealthStatus.OFFLINE -> "🔴"
            HealthStatus.UNKNOWN -> ""
        }
    }

    fun getDetailedHealthBadge(apiName: String?): String {
        if (apiName.isNullOrBlank()) return ""
        val ghost = GhostScanner.getHealth(apiName)
        if (ghost != null && ghost.latencyMs > 0 && ghost.isOnline) {
            return when (ghost.statusTier) {
                ProviderStatusTier.FAST -> "⚡ ${ghost.latencyMs}ms 🟢"
                ProviderStatusTier.MEDIUM -> "${ghost.latencyMs}ms 🟢"
                ProviderStatusTier.SLOW -> "${ghost.latencyMs}ms 🟡"
                ProviderStatusTier.DEAD -> "${ghost.latencyMs}ms 🔴"
            }
        }
        return getHealthBadge(apiName)
    }

    fun getFormattedProviderName(apiName: String?, detailed: Boolean = false): String {
        if (apiName.isNullOrBlank()) return ""
        val badge = if (detailed) getDetailedHealthBadge(apiName) else getHealthBadge(apiName)
        return if (badge.isNotBlank()) "$apiName $badge" else apiName
    }

    fun recordResponse(apiName: String?, latencyMs: Long, success: Boolean) {
        if (apiName.isNullOrBlank()) return
        recordResult(apiName, success)
        GhostScanner.recordSearchLatency(apiName, latencyMs, success)
    }

    private val activeProbes = ConcurrentHashMap.newKeySet<String>()
    private val lastProbeTime = ConcurrentHashMap<String, Long>()

    /**
     * Viewport-scoped lazy micro-probing: probes only the visible/candidate providers
     * with a 60-second cooldown cache. Does NOT flood the network or cause buffer bloat.
     * Fires onUpdate on Dispatchers.Main after each probe resolves.
     */
    fun probeViewportProviders(
        apis: List<MainAPI>,
        limit: Int = 6,
        onUpdate: (() -> Unit)? = null
    ) {
        val now = System.currentTimeMillis()
        val targets = apis
            .filter { api ->
                val last = lastProbeTime[api.name] ?: 0L
                (now - last > 60_000L) && !activeProbes.contains(api.name)
            }
            .take(limit)

        if (targets.isEmpty()) return

        targets.forEach { activeProbes.add(it.name) }

        ioSafe {
            targets.map { api ->
                async {
                    try {
                        val health = GhostScanner.pingProvider(api)
                        recordResult(api.name, health.isOnline)
                        lastProbeTime[api.name] = System.currentTimeMillis()
                    } catch (e: Throwable) {
                        lastProbeTime[api.name] = System.currentTimeMillis()
                    } finally {
                        activeProbes.remove(api.name)
                    }
                    if (onUpdate != null) {
                        withContext(Dispatchers.Main) {
                            onUpdate.invoke()
                        }
                    }
                }
            }.awaitAll()
        }
    }

    fun clear() {
        healthMap.clear()
        activeProbes.clear()
        lastProbeTime.clear()
    }
}
