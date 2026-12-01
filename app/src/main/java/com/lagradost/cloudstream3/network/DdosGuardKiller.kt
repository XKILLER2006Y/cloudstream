package com.lagradost.cloudstream3.network

import androidx.annotation.AnyThread
import com.lagradost.cloudstream3.app
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.cookies
import kotlinx.coroutines.CancellationException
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
    @Volatile
    private var ddosBypassPath: String? = null

    override fun intercept(chain: Interceptor.Chain): Response = runBlocking(Dispatchers.IO) {
        val request = chain.request()
        if (alwaysBypass) return@runBlocking bypassDdosGuard(chain, request)

        val host = request.url.host
        val cachedCookies = savedCookiesMap[host]
        val initialRequest = if (!cachedCookies.isNullOrEmpty()) {
            val headers = getHeaders(request.headers.toMap(), cachedCookies + request.cookies)
            request.newBuilder().headers(headers).build()
        } else {
            request
        }

        val response = chain.proceed(initialRequest)
        return@runBlocking if (response.code == 403) {
            response.close()
            if (cachedCookies != null) {
                savedCookiesMap.remove(host, cachedCookies)
            } else {
                savedCookiesMap.remove(host)
            }
            bypassDdosGuard(chain, request)
        } else response
    }

    private suspend fun bypassDdosGuard(chain: Interceptor.Chain, request: Request): Response {
        val host = request.url.host
        val lock = hostLocks.computeIfAbsent(host) { Mutex() }

        val cookies = lock.withLock {
            savedCookiesMap[host] ?: run {
                val path = ddosBypassPath ?: bypassPathLock.withLock {
                    ddosBypassPath ?: try {
                        Regex("'(.*?)'").find(
                            app.get(
                                "https://check.ddos-guard.net/check.js"
                            ).text
                        )?.groupValues?.getOrNull(1)?.also { ddosBypassPath = it }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    }
                }

                val bypassCookies = if (path != null) {
                    val bypassUrl = request.url.scheme + "://" + host + path
                    try {
                        val resp = app.get(bypassUrl)
                        resp.okhttpResponse.use {
                            resp.cookies.also { fetchedCookies ->
                                savedCookiesMap[host] = fetchedCookies
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    } ?: emptyMap()
                } else {
                    emptyMap()
                }
                bypassCookies
            }
        }

        val headers = getHeaders(request.headers.toMap(), cookies + request.cookies)
        val res = chain.proceed(
            request.newBuilder()
                .headers(headers)
                .build()
        )
        if (res.code == 403) {
            savedCookiesMap.remove(host)
        }
        return res
    }
}