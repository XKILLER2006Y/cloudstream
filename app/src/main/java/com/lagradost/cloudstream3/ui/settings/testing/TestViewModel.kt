package com.lagradost.cloudstream3.ui.settings.testing

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.utils.Coroutines.atomicListOf
import com.lagradost.cloudstream3.utils.TestingUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import java.util.concurrent.atomic.AtomicInteger

class TestViewModel : ViewModel() {
    data class TestProgress(
        val passed: Int,
        val failed: Int,
        val total: Int
    )

    enum class ProviderFilter {
        All,
        Passed,
        Failed
    }

    private val _providerProgress = MutableLiveData<TestProgress>(null)
    val providerProgress: LiveData<TestProgress> = _providerProgress

    private val _providerResults =
        MutableLiveData<List<Triple<MainAPI, TestingUtils.TestResultProvider, TestingUtils.Logger>>>(
            emptyList()
        )

    val providerResults: LiveData<List<Triple<MainAPI, TestingUtils.TestResultProvider, TestingUtils.Logger>>> =
        _providerResults

    private var scope: CoroutineScope? = null
    val isRunningTest
        get() = scope != null

    private val runGeneration = AtomicInteger(0)
    private var filter = ProviderFilter.All
    private val providers =
        atomicListOf<Triple<MainAPI, TestingUtils.TestResultProvider, TestingUtils.Logger>>()
    private var passed = 0
    private var failed = 0
    private var total = 0

    private fun postProvidersLocked() {
        val filtered = when (filter) {
            ProviderFilter.All -> providers.toList()
            ProviderFilter.Passed -> providers.filter { it.second.success }
            ProviderFilter.Failed -> providers.filter { !it.second.success }
        }
        _providerResults.postValue(filtered)
    }

    private fun postStateLocked() {
        _providerProgress.postValue(TestProgress(passed, failed, total))
        postProvidersLocked()
    }

    fun setFilterMethod(filter: ProviderFilter) {
        providers.withLock {
            if (this.filter == filter) return@withLock
            this.filter = filter
            postProvidersLocked()
        }
    }

    private fun addProvider(
        generation: Int,
        api: MainAPI,
        results: TestingUtils.TestResultProvider,
        logger: TestingUtils.Logger
    ) {
        providers.withLock {
            if (generation != runGeneration.get()) return@withLock
            val index = providers.indexOfFirst { it.first == api }
            val triple = Triple(api, results, logger)
            if (index == -1) {
                providers.add(triple)
                if (results.success) passed++ else failed++
            } else {
                val previousSuccess = providers[index].second.success
                providers[index] = triple
                if (previousSuccess != results.success) {
                    if (results.success) {
                        passed++
                        failed--
                    } else {
                        passed--
                        failed++
                    }
                }
            }
            postStateLocked()
        }
    }

    fun init() {
        val count = APIHolder.allProviders.withLock { APIHolder.allProviders.size }
        providers.withLock {
            total = count
            postStateLocked()
        }
    }

    fun startTest() {
        stopTest()
        val generation = runGeneration.incrementAndGet()
        val testScope = CoroutineScope(Dispatchers.Default)
        scope = testScope

        val apis = APIHolder.allProviders.withLock { APIHolder.allProviders.toTypedArray() }
        providers.withLock {
            total = apis.size
            failed = 0
            passed = 0
            providers.clear()
            postStateLocked()
        }

        TestingUtils.getDeferredProviderTests(testScope, apis) { api, result, log ->
            addProvider(generation, api, result, log)
        }
    }

    fun stopTest() {
        runGeneration.incrementAndGet()
        scope?.cancel()
        scope = null
    }

    override fun onCleared() {
        stopTest()
        super.onCleared()
    }
}