package com.lagradost.cloudstream3.network

import androidx.annotation.AnyThread
import com.lagradost.cloudstream3.app
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.Requests.Companion.await
import com.lagradost.nicehttp.cookies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap

/**
 * @param alwaysBypass will pre-emptively fetch ddos guard cookies if true.
 * If false it will only try to get cookies when a request returns 403
 * */
// As seen in https://github.com/anime-dl/anime-downloader/blob/master/anime_downloader/sites/erairaws.py
@AnyThread
class DdosGuardKiller(private val alwaysBypass: Boolean) : Interceptor {
    val savedCookiesMap = ConcurrentHashMap<String, Map<String, String>>()

    private val hostLocks = ConcurrentHashMap<String, Mutex>()
    private val bypassPathLock = Mutex()
    private var ddosBypassPath: String? = null

    override fun intercept(chain: Interceptor.Chain): Response = runBlocking(Dispatchers.IO) {
        val request = chain.request()
        if (alwaysBypass) return@runBlocking bypassDdosGuard(request)

        val response = chain.proceed(request)
        return@runBlocking if (response.code == 403) {
            response.close()
            bypassDdosGuard(request)
        } else response
    }

    private suspend fun bypassDdosGuard(request: Request): Response {
        val host = request.url.host
        val lock = hostLocks.getOrPut(host) { Mutex() }

        val cookies = lock.withLock {
            savedCookiesMap[host] ?: run {
                val path = ddosBypassPath ?: bypassPathLock.withLock {
                    ddosBypassPath ?: Regex("'(.*?)'").find(
                        app.get(
                            "https://check.ddos-guard.net/check.js"
                        ).text
                    )?.groupValues?.get(1)?.also { ddosBypassPath = it }
                }

                val bypassUrl = request.url.scheme + "://" + host + (path ?: "")
                Requests().get(bypassUrl).cookies.also { fetchedCookies ->
                    savedCookiesMap[host] = fetchedCookies
                }
            }
        }

        val headers = getHeaders(request.headers.toMap(), cookies + request.cookies)
        return app.baseClient.newCall(
            request.newBuilder()
                .headers(headers)
                .build()
        ).await()
    }
}