package com.lagradost.cloudstream3.network

import android.util.Log
import android.webkit.CookieManager
import androidx.annotation.AnyThread
import com.lagradost.cloudstream3.mvvm.debugWarning
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.nicehttp.cookies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap

@AnyThread
class CloudflareKiller : Interceptor {
    companion object {
        const val TAG = "CloudflareKiller"
        private val ERROR_CODES = listOf(403, 503)
        private val CLOUDFLARE_SERVERS = listOf("cloudflare-nginx", "cloudflare")
        fun parseCookieMap(cookie: String): Map<String, String> {
            return cookie.split(";").associate {
                val split = it.split("=", limit = 2)
                (split.getOrNull(0)?.trim() ?: "") to (split.getOrNull(1)?.trim() ?: "")
            }.filter { it.key.isNotBlank() && it.value.isNotBlank() }
        }
    }

    init {
        // Needs to clear cookies between sessions to generate new cookies.
        safe {
            // This can throw an exception on unsupported devices :(
            CookieManager.getInstance().removeAllCookies(null)
        }
    }

    val savedCookies = ConcurrentHashMap<String, Map<String, String>>()
    private val hostLocks = ConcurrentHashMap<String, Mutex>()

    /**
     * Gets the headers with cookies, webview user agent included!
     * */
    fun getCookieHeaders(url: String): Headers {
        val userAgentHeaders = WebViewResolver.webViewUserAgent?.let {
            mapOf("user-agent" to it)
        } ?: emptyMap()

        val host = url.toHttpUrlOrNull()?.host
        return getHeaders(userAgentHeaders, host?.let { savedCookies[it] } ?: emptyMap())
    }

    override fun intercept(chain: Interceptor.Chain): Response = runBlocking(Dispatchers.IO) {
        val request = chain.request()

        when (val cookies = savedCookies[request.url.host]) {
            null -> {
                val response = chain.proceed(request)
                if (!(response.header("Server") in CLOUDFLARE_SERVERS && response.code in ERROR_CODES)) {
                    return@runBlocking response
                } else if (chain.call().isCanceled() || WebViewSearchGuard.isBulkSearchActive()) {
                    return@runBlocking response
                } else {
                    response.close()
                    bypassCloudflare(chain, request)?.let {
                        Log.d(TAG, "Succeeded bypassing cloudflare: ${request.url}")
                        return@runBlocking it
                    }
                }
            }
            else -> {
                val response = proceed(chain, request, cookies)
                if (response.header("Server") in CLOUDFLARE_SERVERS && response.code in ERROR_CODES) {
                    if (chain.call().isCanceled() || WebViewSearchGuard.isBulkSearchActive()) {
                        return@runBlocking response
                    }
                    response.close()
                    savedCookies.remove(request.url.host, cookies)
                    bypassCloudflare(chain, request, forceWebView = true)?.let {
                        Log.d(TAG, "Succeeded refreshing expired cloudflare cookies: ${request.url}")
                        return@runBlocking it
                    }
                } else {
                    return@runBlocking response
                }
            }
        }

        debugWarning({ true }) { "Failed cloudflare at: ${request.url}" }
        return@runBlocking chain.proceed(request)
    }

    private fun getWebViewCookie(url: String): String? {
        return safe {
            CookieManager.getInstance()?.getCookie(url)
        }
    }

    /**
     * Returns true if the cf cookies were successfully fetched from the CookieManager
     * Also saves the cookies.
     * */
    private fun trySolveWithSavedCookies(request: Request): Boolean {
        // Not sure if this takes expiration into account
        return getWebViewCookie(request.url.toString())?.let { cookie ->
            cookie.contains("cf_clearance").also { solved ->
                if (solved) savedCookies[request.url.host] = parseCookieMap(cookie)
            }
        } ?: false
    }

    private fun proceed(chain: Interceptor.Chain, request: Request, cookies: Map<String, String>): Response {
        val userAgentMap = WebViewResolver.getWebViewUserAgent()?.let {
            mapOf("user-agent" to it)
        } ?: emptyMap()

        val filteredHeaders = request.headers.toMap().filterKeys { !it.equals("user-agent", ignoreCase = true) }
        val headers =
            getHeaders(filteredHeaders + userAgentMap, cookies + request.cookies)
        return chain.proceed(
            request.newBuilder()
                .headers(headers)
                .build()
        )
    }

    private suspend fun bypassCloudflare(
        chain: Interceptor.Chain,
        request: Request,
        forceWebView: Boolean = false
    ): Response? {
        if (chain.call().isCanceled()) return null
        val host = request.url.host
        val lock = hostLocks.computeIfAbsent(host) { Mutex() }

        return lock.withLock {
            if (chain.call().isCanceled()) return@withLock null
            // Check if another concurrent request already solved and populated savedCookies
            savedCookies[host]?.let { cookies ->
                return@withLock proceed(chain, request, cookies)
            }

            val url = request.url.toString()

            // Force WebView refresh when retrying after expired cf_clearance cookies
            if (forceWebView || !trySolveWithSavedCookies(request)) {
                if (chain.call().isCanceled() || WebViewSearchGuard.isBulkSearchActive()) {
                    Log.d(TAG, "Skipping interactive cloudflare WebView during canceled/bulk search: ${request.url}")
                    return@withLock null
                }
                Log.d(TAG, "Loading webview to solve cloudflare for ${request.url}")
                WebViewResolver(
                    // Never exit based on url
                    Regex(".^"),
                    // Cloudflare needs default user agent
                    userAgent = null,
                    // Cannot use okhttp (i think intercepting cookies fails which causes the issues)
                    useOkhttp = false,
                    // Match every url for the requestCallBack
                    additionalUrls = listOf(Regex(".")),
                    timeout = 20_000L
                ).resolveUsingWebView(
                    url
                ) {
                    trySolveWithSavedCookies(request)
                }
            }

            val cookies = savedCookies[host] ?: return@withLock null
            proceed(chain, request, cookies)
        }
    }
}