package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.network.ProviderStatusTier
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
        val successes: AtomicInteger = AtomicInteger(0),
        val failures: AtomicInteger = AtomicInteger(0),
        var lastSearchSession: Int = 0,
        var lastUpdatedMs: Long = System.currentTimeMillis()
    )

    private val healthMap = ConcurrentHashMap<String, HealthRecord>()
    private val searchSessionCounter = AtomicInteger(1)

    /**
     * Called whenever a new search query begins.
     * Regenerates health state: clears transient failure penalties from previous searches
     * so that a provider marked unhealthy or missing in search #1 is NOT marked unhealthy in search #2.
     */
    fun onNewSearchStarted() {
        val newSession = searchSessionCounter.incrementAndGet()
        healthMap.forEach { (_, record) ->
            // Reset failure count from prior searches so the new search starts with a clean slate
            record.failures.set(0)
            record.lastSearchSession = newSession
            record.lastUpdatedMs = System.currentTimeMillis()
        }
    }

    fun recordResult(apiName: String?, success: Boolean) {
        if (apiName.isNullOrBlank()) return
        val currentSession = searchSessionCounter.get()
        val record = healthMap.getOrPut(apiName) {
            HealthRecord(lastSearchSession = currentSession)
        }

        // Auto-regenerate on new search session
        if (record.lastSearchSession != currentSession) {
            record.lastSearchSession = currentSession
            record.failures.set(0)
        }

        if (success) {
            record.successes.incrementAndGet()
            // Success cancels out prior failures immediately
            record.failures.set(0)
        } else {
            record.failures.incrementAndGet()
        }

        record.lastUpdatedMs = System.currentTimeMillis()

        // Keep a rolling window of max 10 attempts
        val total = record.successes.get() + record.failures.get()
        if (total > 10) {
            record.successes.set((record.successes.get() * 0.5).toInt())
            record.failures.set((record.failures.get() * 0.5).toInt())
        }
    }

    fun getHealth(apiName: String?): HealthStatus {
        if (apiName.isNullOrBlank()) return HealthStatus.UNKNOWN
        val record = healthMap[apiName]
        if (record != null) {
            val succ = record.successes.get()
            val fail = record.failures.get()
            val total = succ + fail
            if (total >= 2) {
                val rate = succ.toFloat() / total
                return when {
                    rate >= 0.60f -> HealthStatus.ONLINE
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
            return when (ghost.statusTier) {
                ProviderStatusTier.FAST -> HealthStatus.ONLINE
                ProviderStatusTier.MEDIUM -> HealthStatus.ONLINE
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
        if (ghost != null && ghost.latencyMs > 0) {
            return when (ghost.statusTier) {
                ProviderStatusTier.FAST -> "⚡ ${ghost.latencyMs}ms 🟢"
                ProviderStatusTier.MEDIUM -> "${ghost.latencyMs}ms 🟡"
                ProviderStatusTier.SLOW -> "🐢 ${ghost.latencyMs}ms 🟠"
                ProviderStatusTier.DEAD -> "✕ Down 🔴"
            }
        }
        return getHealthBadge(apiName)
    }

    fun getFormattedProviderName(apiName: String?, detailed: Boolean = false): String {
        if (apiName.isNullOrBlank()) return ""
        val badge = if (detailed) getDetailedHealthBadge(apiName) else getHealthBadge(apiName)
        return if (badge.isNotBlank()) "$apiName $badge" else apiName
    }

    fun clear() {
        healthMap.clear()
    }
}
