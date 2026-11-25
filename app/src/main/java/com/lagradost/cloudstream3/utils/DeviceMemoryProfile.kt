package com.lagradost.cloudstream3.utils

import android.app.ActivityManager
import android.content.Context

/**
 * Unified RAM-tier budget resolver spanning ultra-low-RAM TV sticks (Mi TV 4A 1 GB,
 * Shield TV 2 GB) up to flagship devices (Samsung Galaxy S26 Ultra 12-16 GB).
 */
object DeviceMemoryProfile {
    enum class MemoryTier {
        CRITICAL_LOW_RAM,
        CONSTRAINED_RAM,
        STANDARD,
        FLAGSHIP,
    }

    data class MemoryBudget(
        val tier: MemoryTier,
        val playerBufferBytes: Int,
        val playerMaxBufferMs: Int,
        val coilMemoryPercent: Double,
        val searchConcurrency: Int,
        val searchProviderTimeoutMs: Long,
    )

    private const val MB = 1024 * 1024

    fun resolveBudget(
        totalMemMb: Long,
        availMemMb: Long,
        isLowRamDevice: Boolean,
        isTv: Boolean,
        isMetered: Boolean = false,
    ): MemoryBudget {
        val tier = when {
            isLowRamDevice || (totalMemMb in 1..1536) -> MemoryTier.CRITICAL_LOW_RAM
            (totalMemMb in 1537..2560) || availMemMb in 0 until 256 -> MemoryTier.CONSTRAINED_RAM
            totalMemMb in 2561..6144 -> MemoryTier.STANDARD
            else -> MemoryTier.FLAGSHIP
        }

        return when (tier) {
            MemoryTier.CRITICAL_LOW_RAM -> MemoryBudget(
                tier = tier,
                playerBufferBytes = 20 * MB,
                playerMaxBufferMs = 22_000,
                coilMemoryPercent = 0.10,
                searchConcurrency = 4,
                searchProviderTimeoutMs = 8_000L,
            )

            MemoryTier.CONSTRAINED_RAM -> MemoryBudget(
                tier = tier,
                playerBufferBytes = 36 * MB,
                playerMaxBufferMs = 35_000,
                coilMemoryPercent = 0.15,
                searchConcurrency = 6,
                searchProviderTimeoutMs = 8_000L,
            )

            MemoryTier.STANDARD -> MemoryBudget(
                tier = tier,
                playerBufferBytes = if (isMetered) 48 * MB else 96 * MB,
                playerMaxBufferMs = if (isMetered) 45_000 else 90_000,
                coilMemoryPercent = if (isTv) 0.20 else 0.25,
                searchConcurrency = if (isTv) 8 else 12,
                searchProviderTimeoutMs = 10_000L,
            )

            MemoryTier.FLAGSHIP -> MemoryBudget(
                tier = tier,
                playerBufferBytes = if (isMetered) 48 * MB else 192 * MB,
                playerMaxBufferMs = if (isMetered) 45_000 else 150_000,
                coilMemoryPercent = 0.30,
                searchConcurrency = if (isTv) 10 else 16,
                searchProviderTimeoutMs = 10_000L,
            )
        }
    }

    fun inspect(
        context: Context?,
        isTv: Boolean,
        isMetered: Boolean = false,
    ): MemoryBudget {
        if (context == null) {
            return resolveBudget(
                totalMemMb = 4096L,
                availMemMb = 2048L,
                isLowRamDevice = false,
                isTv = isTv,
                isMetered = isMetered,
            )
        }
        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        try {
            actManager?.getMemoryInfo(memInfo)
        } catch (_: Throwable) {}

        val totalMemMb = memInfo.totalMem / MB
        val availMemMb = memInfo.availMem / MB
        val lowRamFlag = actManager?.isLowRamDevice == true || memInfo.lowMemory

        return resolveBudget(
            totalMemMb = totalMemMb,
            availMemMb = availMemMb,
            isLowRamDevice = lowRamFlag,
            isTv = isTv,
            isMetered = isMetered,
        )
    }
}
