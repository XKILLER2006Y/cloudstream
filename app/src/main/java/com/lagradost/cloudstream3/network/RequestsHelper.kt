package com.lagradost.cloudstream3.network

import android.content.Context
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.mvvm.launchSafe
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.cloudstream3.utils.Coroutines
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.ignoreAllSSLErrors
import okhttp3.Cache
import okhttp3.Headers
import okhttp3.Headers.Companion.toHeaders
import okhttp3.OkHttpClient
import org.conscrypt.Conscrypt
import java.io.File
import java.security.Security

// Backwards compatible constructor, mark as deprecated later
fun Requests.initClient(context: Context) {
    this.baseClient = buildDefaultClient(context)
}

/** Only use ignoreSSL if you know what you are doing*/
fun Requests.initClient(context: Context, ignoreSSL: Boolean = false) {
    this.baseClient = buildDefaultClient(context, ignoreSSL)
}


// Backwards compatible constructor, mark as deprecated later
fun buildDefaultClient(context: Context): OkHttpClient {
    return buildDefaultClient(context, false)
}

private val conscryptInstalled by lazy {
    safe { Security.insertProviderAt(Conscrypt.newProvider(), 1) }
}

@Volatile
private var sharedCache: Cache? = null

private object RequestsHelperLock

private fun getOrCreateCache(context: Context): Cache {
    return sharedCache ?: synchronized(RequestsHelperLock) {
        sharedCache ?: Cache(
            directory = File(context.cacheDir, "http_cache"),
            maxSize = 50L * 1024L * 1024L // 50 MiB
        ).also { sharedCache = it }
    }
}

private val sharedConnectionPool by lazy {
    okhttp3.ConnectionPool(maxIdleConnections = 64, keepAliveDuration = 5, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
}

private val sharedDispatcher by lazy {
    okhttp3.Dispatcher().apply {
        maxRequests = 128
        maxRequestsPerHost = 32
    }
}

/** Only use ignoreSSL if you know what you are doing*/
fun buildDefaultClient(context: Context, ignoreSSL: Boolean = false): OkHttpClient {
    conscryptInstalled

    val settingsManager = PreferenceManager.getDefaultSharedPreferences(context)
    val dns = settingsManager.getInt(context.getString(R.string.dns_key), 2) // Default to Cloudflare DoH (2)
    val baseClient = OkHttpClient.Builder()
        .dispatcher(sharedDispatcher)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectionPool(sharedConnectionPool)
        .apply {
            if (!ignoreSSL) {
                cache(getOrCreateCache(context))
            }
        }
        .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .apply {
            if (ignoreSSL) {
                ignoreAllSSLErrors()
            }
        }
        .apply {
            when (dns) {
                0 -> addSmartAutoDns() // Auto: System DNS with silent Cloudflare DoH fallback on ISP blocks
                1 -> addGoogleDns()
                2 -> addCloudFlareDns()
//                3 -> addOpenDns()
                4 -> addAdGuardDns()
                5 -> addDNSWatchDns()
                6 -> addQuad9Dns()
                7 -> addDnsSbDns()
                8 -> addCanadianShieldDns()
                else -> addSmartAutoDns()
            }
        }
        // Needs to be build as otherwise the other builders will change this object
        .build()
    return baseClient
}

fun warmUpNetworkStack() {
    Coroutines.workerScope.launchSafe {
        val hosts = listOf(
            "cloudflare-dns.com",
            "dns.google",
            "image.tmdb.org",
            "raw.githubusercontent.com"
        )
        hosts.forEach { host ->
            try {
                sharedDispatcher.executorService.execute {
                    try {
                        java.net.InetAddress.getAllByName(host)
                    } catch (_: Exception) {}
                }
            } catch (_: Exception) {}
        }
    }
}

private val DEFAULT_HEADERS = mapOf("user-agent" to USER_AGENT)

/**
 * Set headers > Set cookies > Default headers > Default Cookies
 * TODO REMOVE AND REPLACE WITH NICEHTTP
 */
fun getHeaders(
    headers: Map<String, String>,
    cookie: Map<String, String>
): Headers {
    val cookieMap =
        if (cookie.isNotEmpty()) mapOf(
            "Cookie" to cookie.entries.joinToString("; ") {
                "${it.key}=${it.value}"
            }) else mapOf()
    val filteredHeaders =
        if (cookieMap.isNotEmpty()) {
            headers.filterKeys { !it.equals("cookie", ignoreCase = true) }
        } else {
            headers
        }
    val lowerKeys = (filteredHeaders.keys + cookieMap.keys).map { it.lowercase() }.toSet()
    val filteredDefault = DEFAULT_HEADERS.filterKeys { it.lowercase() !in lowerKeys }
    val tempHeaders = (filteredDefault + filteredHeaders + cookieMap)
    return tempHeaders.toHeaders()
}