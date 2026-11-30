package com.lagradost.cloudstream3.network

import java.util.concurrent.atomic.AtomicInteger

/**
 * Tracks active multi-provider bulk search scopes so background search workers
 * fail fast instead of spawning long-lived WebViews that bloat memory or pollute
 * foreground accessibility/window state.
 */
object WebViewSearchGuard {
    private val bulkSearchDepth = AtomicInteger(0)

    fun isBulkSearchActive(): Boolean = bulkSearchDepth.get() > 0

    suspend fun <T> withBulkSearch(block: suspend () -> T): T {
        bulkSearchDepth.incrementAndGet()
        return try {
            block()
        } finally {
            bulkSearchDepth.updateAndGet { current -> if (current > 0) current - 1 else 0 }
        }
    }

    fun resetForTest() {
        bulkSearchDepth.set(0)
    }
}
