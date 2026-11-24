package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.mvvm.logError
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Short for "Asynchronous Map", runs on all values concurrently,
 * this means that if you are not doing networking, you should use a regular map
 */
@Throws(CancellationException::class)
suspend fun <K, V, R> Map<out K, V>.amap(f: suspend (Map.Entry<K, V>) -> R): List<R> =
    coroutineScope {
        ensureActive()
        map { async { f(it) } }.awaitAll()
    }

/**
 * Short for "Asynchronous Parallel Map", but is not really parallel, only concurrent.
 */
@Deprecated(
    "This blocks with runBlocking, and should not be used inside a suspended context",
    replaceWith = ReplaceWith("amap(f)", "com.lagradost.cloudstream3.amap"),
    level = DeprecationLevel.ERROR
)
@Throws(CancellationException::class)
fun <K, V, R> Map<out K, V>.apmap(f: suspend (Map.Entry<K, V>) -> R): List<R> = runBlocking {
    map { async { f(it) } }.awaitAll()
}

/**
 * Short for "Asynchronous Map", runs on all values concurrently,
 * this means that if you are not doing networking, you should use a regular map
 */
@Throws(CancellationException::class)
suspend fun <A, B> List<A>.amap(f: suspend (A) -> B): List<B> =
    coroutineScope {
        ensureActive()
        map { async { f(it) } }.awaitAll()
    }

/**
 * Short for "Asynchronous Parallel Map", but is not really parallel, only concurrent.
 */
@Deprecated(
    "This blocks with runBlocking, and should not be used inside a suspended context",
    replaceWith = ReplaceWith("amap(f)", "com.lagradost.cloudstream3.amap"),
    level = DeprecationLevel.ERROR
)
@Throws(CancellationException::class)
fun <A, B> List<A>.apmap(f: suspend (A) -> B): List<B> = runBlocking {
    map { async { f(it) } }.awaitAll()
}

/**
 * Short for "Asynchronous Parallel Map" with an Index, but is not really parallel, only concurrent.
 */
@Deprecated(
    "This blocks with runBlocking, and should not be used inside a suspended context",
    replaceWith = ReplaceWith("amapIndexed(f)", "com.lagradost.cloudstream3.amapIndexed"),
    level = DeprecationLevel.ERROR
)
@Throws(CancellationException::class)
fun <A, B> List<A>.apmapIndexed(f: suspend (index: Int, A) -> B): List<B> = runBlocking {
    mapIndexed { index, a -> async { f(index, a) } }.awaitAll()
}

/**
 * Short for "Asynchronous Map" with an Index, runs on all values concurrently,
 * this means that if you are not doing networking, you should use a regular mapIndexed
 */
@Throws(CancellationException::class)
suspend fun <A, B> List<A>.amapIndexed(f: suspend (index: Int, A) -> B): List<B> =
    coroutineScope {
        ensureActive()
        mapIndexed { index, a -> async { f(index, a) } }.awaitAll()
    }

/**
 * Short for "Argument Asynchronous Map" because it allows for a variadic number of paramaters.
 *
 * Runs all different functions at the same time and awaits for all to be finished, then returns
 * a list of all those items or null if they fail. However Unit is often used.
 */
@Deprecated(
    "This blocks with runBlocking, and should not be used inside a suspended context",
    replaceWith = ReplaceWith("runAllAsync(transforms)", "com.lagradost.cloudstream3.runAllAsync"),
    level = DeprecationLevel.ERROR
)
@Throws(CancellationException::class)
fun <R> argamap(
    vararg transforms: suspend () -> R,
) : List<R?> = runBlocking {
    transforms.map {
        async {
            try {
                it.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError(e)
                null
            }
        }
    }.map { it.await() }
}

/**
 * Runs all different functions at the same time and awaits for all to be finished, then returns
 * a list of all those items or null if they fail. However Unit is often used.
 */
@Throws(CancellationException::class)
suspend fun <R> runAllAsync(
    vararg transforms: suspend () -> R,
) : List<R?> = coroutineScope {
    ensureActive()
    transforms.map { fn ->
        async {
            try {
                fn.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError(e)
                null
            }
        }
    }.awaitAll()
}

/** amap with stronger cancellation guarantee, aka will only return when each job is joined */
@OptIn(DelicateCoroutinesApi::class)
@InternalAPI
@Throws
suspend fun <A, B> Collection<A>.cmap(f: suspend (A) -> B): List<B> =
    supervisorScope {
        // 1. Spawn all jobs
        map { async { f(it) } }.map { deferred ->
            // 2. Await all jobs without throwing, and join if canceled
            try {
                Result.success(deferred.await())
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    deferred.join()
                }
                Result.failure(e)
            } catch (t : Throwable) {
                Result.failure(t)
            }
            // 3. Throw if something goes wrong
        }.map { it.getOrThrow() }
    }

/**
 * Concurrency-bounded asynchronous map with Semaphore.
 * Limits simultaneous in-flight operations to [concurrency] slots to prevent
 * socket exhaustion, HTTP 429 rate limits, and memory spikes.
 */
@Throws(CancellationException::class)
suspend fun <A, B> List<A>.amap(concurrency: Int, f: suspend (A) -> B): List<B> {
    if (concurrency <= 0 || isEmpty()) return this.amap<A, B>(f)
    val semaphore = Semaphore(concurrency)
    return coroutineScope {
        ensureActive()
        map { item ->
            async {
                semaphore.withPermit { f(item) }
            }
        }.awaitAll()
    }
}

/**
 * Concurrency-bounded asynchronous map with index.
 */
@Throws(CancellationException::class)
suspend fun <A, B> List<A>.amapIndexed(concurrency: Int, f: suspend (index: Int, A) -> B): List<B> {
    if (concurrency <= 0 || isEmpty()) return this.amapIndexed<A, B>(f)
    val semaphore = Semaphore(concurrency)
    return coroutineScope {
        ensureActive()
        mapIndexed { index, item ->
            async {
                semaphore.withPermit { f(index, item) }
            }
        }.awaitAll()
    }
}

/**
 * Concurrency-bounded asynchronous map for maps.
 */
@Throws(CancellationException::class)
suspend fun <K, V, R> Map<out K, V>.amap(concurrency: Int, f: suspend (Map.Entry<K, V>) -> R): List<R> {
    if (concurrency <= 0 || isEmpty()) return this.amap<K, V, R>(f)
    val semaphore = Semaphore(concurrency)
    return coroutineScope {
        ensureActive()
        map { entry ->
            async {
                semaphore.withPermit { f(entry) }
            }
        }.awaitAll()
    }
}
