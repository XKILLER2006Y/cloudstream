package com.lagradost.cloudstream3.network

import androidx.compose.runtime.Immutable
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKeys
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.ConcurrentHashMap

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

object GhostScanner {
    private const val GHOST_SCANNER_FOLDER = "ghost_scanner_health_v1"
    private val healthCache = ConcurrentHashMap<String, ProviderHealth>()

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
            val response = app.get(
                url = api.mainUrl,
                timeout = 5000L,
                verify = true
            )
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
}
