package com.lagradost.cloudstream3.network

import android.content.Context
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.mvvm.safe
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

internal val conscryptInstalled by lazy {
    safe { Security.insertProviderAt(Conscrypt.newProvider(), 1) }
}

fun ensureSecurityProviders() {
    conscryptInstalled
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

internal val sharedConnectionPool by lazy {
    okhttp3.ConnectionPool(maxIdleConnections = 32, keepAliveDuration = 5, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
}

/**
 * Handles SNI and TLS alignment across CDN edge reverse proxies.
 * If an HTTPS request fails with SSLHandshakeException when a custom Host header is present,
 * retries with the URL host set to the Host header so SNI and certificate SAN match.
 */
class TlsSniFallbackInterceptor : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val hostHeader = request.header("Host") ?: request.header("host")
        val urlHost = request.url.host

        return try {
            chain.proceed(request)
        } catch (sslEx: javax.net.ssl.SSLHandshakeException) {
            if (hostHeader != null &&
                !hostHeader.equals(urlHost, ignoreCase = true) &&
                !ResilientDnsResolver.isNumericIpAddress(hostHeader)
            ) {
                try {
                    val fixedUrl = request.url.newBuilder().host(hostHeader).build()
                    val fixedRequest = request.newBuilder().url(fixedUrl).build()
                    return chain.proceed(fixedRequest)
                } catch (_: Throwable) {
                    // Fall through to rethrow original SSL exception
                }
            }
            throw sslEx
        }
    }
}

/** Only use ignoreSSL if you know what you are doing*/
fun buildDefaultClient(context: Context, ignoreSSL: Boolean = false): OkHttpClient {
    ensureSecurityProviders()
    
    val settingsManager = PreferenceManager.getDefaultSharedPreferences(context)
    val dns = settingsManager.getInt(context.getString(R.string.dns_key), 2) // Default to Cloudflare DoH (2)
    val baseClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectionPool(sharedConnectionPool)
        .cache(getOrCreateCache(context))
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .connectionSpecs(
            listOf(
                okhttp3.ConnectionSpec.MODERN_TLS,
                okhttp3.ConnectionSpec.COMPATIBLE_TLS,
                okhttp3.ConnectionSpec.CLEARTEXT
            )
        )
        .addInterceptor(TlsSniFallbackInterceptor())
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
            "Cookie" to cookie.entries.joinToString(" ") {
                "${it.key}=${it.value};"
            }) else mapOf()
    val tempHeaders = (DEFAULT_HEADERS + headers + cookieMap)
    return tempHeaders.toHeaders()
}