package com.lagradost.cloudstream3.utils

import androidx.annotation.AnyThread
import androidx.annotation.MainThread
import com.lagradost.cloudstream3.mvvm.launchSafe
import com.lagradost.cloudstream3.mvvm.logError
import kotlinx.coroutines.*

@AnyThread
expect fun runOnMainThreadNative(@MainThread work: (() -> Unit))

expect val workerDispatcher: CoroutineDispatcher
internal expect annotation class WorkerThread()

object Coroutines {
    val mainScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    val workerScope = CoroutineScope(workerDispatcher + SupervisorJob())

    @AnyThread
    fun <T> T.main(@MainThread work: suspend ((T) -> Unit)): Job {
        val value = this
        return mainScope.launchSafe {
            work(value)
        }
    }

    @AnyThread
    fun <T> T.ioSafe(@WorkerThread work: suspend (CoroutineScope.(T) -> Unit)): Job {
        val value = this
        return workerScope.launchSafe {
            work(value)
        }
    }

    @AnyThread
    suspend fun <T, V> V.ioWorkSafe(@WorkerThread work: suspend (CoroutineScope.(V) -> T)): T? {
        val value = this
        return withContext(workerDispatcher) {
            try {
                work(value)
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                logError(e)
                null
            }
        }
    }

    @AnyThread
    suspend fun <T, V> V.ioWork(@WorkerThread work: suspend (CoroutineScope.(V) -> T)): T {
        val value = this
        return withContext(workerDispatcher) {
            work(value)
        }
    }

    @AnyThread
    suspend fun <T, V> V.mainWork(@MainThread work: suspend (CoroutineScope.(V) -> T)): T {
        val value = this
        return withContext(Dispatchers.Main) {
            work(value)
        }
    }

    @AnyThread
    fun runOnMainThread(@MainThread work: (() -> Unit)) {
        runOnMainThreadNative(work)
    }

    /**
     * Safe to add and remove how you want
     * If you want to iterate over the list then you need to do:
     * list.withLock { code here }
     */
    fun <T> atomicListOf(vararg items: T): AtomicMutableList<T> {
        return AtomicMutableList(items.toMutableList())
    }

    @Deprecated(
        message = "Use atomicListOf() instead.",
        replaceWith = ReplaceWith("atomicListOf(*items)"),
        level = DeprecationLevel.WARNING,
    )
    fun <T> threadSafeListOf(vararg items: T): MutableList<T> = atomicListOf(*items)
}
