package com.lagradost.cloudstream3.utils

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object ProviderHealthHelper {
    enum class HealthStatus {
        ONLINE,    // 🟢 >= 60% success rate
        DEGRADED,  // 🟡 20% to 59% success rate
        OFFLINE,   // 🔴 < 20% success rate (after >= 3 attempts)
        UNKNOWN    // No data yet
    }

    private data class HealthRecord(
        val successes: AtomicInteger = AtomicInteger(0),
        val failures: AtomicInteger = AtomicInteger(0)
    )

    private val healthMap = ConcurrentHashMap<String, HealthRecord>()

    fun recordResult(apiName: String?, success: Boolean) {
        if (apiName.isNullOrBlank()) return
        val record = healthMap.getOrPut(apiName) { HealthRecord() }
        if (success) {
            record.successes.incrementAndGet()
        } else {
            record.failures.incrementAndGet()
        }

        // Keep a rolling window of max 20 attempts
        val total = record.successes.get() + record.failures.get()
        if (total > 20) {
            record.successes.set((record.successes.get() * 0.75).toInt())
            record.failures.set((record.failures.get() * 0.75).toInt())
        }
    }

    fun getHealth(apiName: String?): HealthStatus {
        if (apiName.isNullOrBlank()) return HealthStatus.UNKNOWN
        val record = healthMap[apiName] ?: return HealthStatus.UNKNOWN
        val succ = record.successes.get()
        val fail = record.failures.get()
        val total = succ + fail
        if (total < 2) return HealthStatus.UNKNOWN
        val rate = succ.toFloat() / total
        return when {
            rate >= 0.60f -> HealthStatus.ONLINE
            rate >= 0.20f -> HealthStatus.DEGRADED
            else -> HealthStatus.OFFLINE
        }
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

    fun getFormattedProviderName(apiName: String?): String {
        if (apiName.isNullOrBlank()) return ""
        val badge = getHealthBadge(apiName)
        return if (badge.isNotBlank()) "$apiName $badge" else apiName
    }

    fun clear() {
        healthMap.clear()
    }
}
