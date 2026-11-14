package com.lagradost.cloudstream3.ui.search

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lagradost.cloudstream3.APIHolder.apis
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getAllInFolder
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKeys
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.amap
import com.lagradost.cloudstream3.mvvm.Resource
import com.lagradost.cloudstream3.mvvm.debugAssert
import com.lagradost.cloudstream3.mvvm.debugWarning
import com.lagradost.cloudstream3.mvvm.launchSafe
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.ui.home.HomeViewModel
import com.lagradost.cloudstream3.network.GhostScanner
import com.lagradost.cloudstream3.utils.ProviderHealthHelper
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.ioWorkSafe
import com.lagradost.cloudstream3.utils.DataStoreHelper.currentAccount
import com.lagradost.cloudstream3.ui.settings.Globals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


data class ExpandableSearchList(
    var list: List<SearchResponse>,
    var currentPage: Int,
    var hasNext: Boolean,
    var isHorizontalImages: Boolean = false,
)

const val SEARCH_HISTORY_KEY = "search_history"

class SearchViewModel : ViewModel() {
    private val _searchResponse: MutableLiveData<Resource<ExpandableSearchList>> =
        MutableLiveData()
    val searchResponse: LiveData<Resource<ExpandableSearchList>> get() = _searchResponse

    private val _currentSearch: MutableLiveData<Map<String, ExpandableSearchList>> =
        MutableLiveData()
    val currentSearch: LiveData<Map<String, ExpandableSearchList>> get() = _currentSearch

    private val _currentHistory: MutableLiveData<List<SearchHistoryItem>> = MutableLiveData()
    val currentHistory: LiveData<List<SearchHistoryItem>> get() = _currentHistory

    private val _searchSuggestions: MutableLiveData<List<String>> = MutableLiveData()
    val searchSuggestions: LiveData<List<String>> get() = _searchSuggestions

    private var suggestionJob: Job? = null

    private var repos = apis.withLock { apis.map { APIRepository(it) } }

    fun clearSearch() {
        _searchResponse.postValue(Resource.Success(ExpandableSearchList(emptyList(), 0, false)))
        _currentSearch.postValue(emptyMap())
        expandableSearches.clear()
    }

    var lastQuery: String? = null

    /** Save which providers can searched again and which search result page they are on.
     * Maps provider name to search list.
     * @see [HomeViewModel.expandable] */
    private val expandableSearches: MutableMap<String, ExpandableSearchList> = java.util.concurrent.ConcurrentHashMap()

    private var currentSearchIndex = 0
    private var onGoingSearch: Job? = null

    fun reloadRepos() {
        repos = apis.withLock { apis.map { APIRepository(it) } }
    }

    fun searchAndCancel(
        query: String,
        providersActive: Set<String> = setOf(),
        ignoreSettings: Boolean = false,
        isQuickSearch: Boolean = false,
    ) {
        currentSearchIndex++
        onGoingSearch?.cancel()
        onGoingSearch = search(query, providersActive, ignoreSettings, isQuickSearch)
    }

    fun updateHistory() = viewModelScope.launchSafe {
        ioWorkSafe {
            val items = getAllInFolder<SearchHistoryItem>("$currentAccount/$SEARCH_HISTORY_KEY")
                .sortedByDescending { it.searchedAt }
            _currentHistory.postValue(items)
        }
    }

    /**
     * Fetches search suggestions with debouncing.
     * Waits 300ms before making the API call to avoid too many requests.
     * 
     * @param query The search query to get suggestions for
     */
    fun fetchSuggestions(query: String) {
        suggestionJob?.cancel()
        
        if (query.isBlank() || query.length < 2) {
            _searchSuggestions.postValue(emptyList())
            return
        }
        
        suggestionJob = viewModelScope.launchSafe {
            delay(300) // Debounce
            val suggestions = ioWorkSafe { SearchSuggestionApi.getSuggestions(query) } ?: emptyList()
            _searchSuggestions.postValue(suggestions)
        }
    }

    /**
     * Clears the current search suggestions.
     */
    fun clearSuggestions() {
        suggestionJob?.cancel()
        _searchSuggestions.postValue(emptyList())
    }

    private val expandingProviders = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    // ExpandableHomepageList because the home adapter is reused in the search fragment
    suspend fun expandAndReturn(name: String): HomeViewModel.ExpandableHomepageList? {
        if (!expandingProviders.add(name)) return null
        try {
            val query = lastQuery ?: return null
            val repo = repos.find { it.name == name } ?: return null

            expandableSearches[name]?.let { current ->
            debugAssert({ !current.hasNext }) {
                "Expand called when not needed"
            }

            val nextPage = current.currentPage + 1
            val next = repo.search(query, nextPage)
            if (next is Resource.Success) {
                val nextValue = next.value
                expandableSearches[name]?.apply {
                    this.hasNext = nextValue.hasNext
                    this.currentPage = nextPage

                    debugWarning({ nextValue.items.any { outer -> this.list.any { it.url == outer.url } } }) {
                        "Expanded search contained an item that was previously already in the list.\nQuery = $query, ${nextValue.items} = ${this.list}"
                    }

                    // just to be sure we are not adding the same shit for some reason
                    // Avoids weird behavior in the recyclerview by recreating the list
                    this.list = (this.list + nextValue.items).distinctBy { it.url }
                } ?: debugWarning {
                    "Expanded an item not in search load named $name, current list is ${expandableSearches.keys}"
                }
            } else {
                current.hasNext = false
            }

            _searchResponse.postValue(Resource.Success(bundleSearch(expandableSearches)))
            _currentSearch.postValue(expandableSearches)
        }

            val item = expandableSearches[name] ?: return null
            return HomeViewModel.ExpandableHomepageList(
                HomePageList(name, item.list, isHorizontalImages = item.isHorizontalImages),
                item.currentPage,
                item.hasNext
            )
        } finally {
            expandingProviders.remove(name)
        }
    }

    private fun bundleSearch(lists: MutableMap<String, ExpandableSearchList>): ExpandableSearchList {
        if (lists.size == 1) {
            return lists.values.first()
        }

        val list = ArrayList<SearchResponse>()
        // Sort providers by health & latency so that fastest, verified-working providers
        // are interleaved first, while degraded or dead providers are placed at the back
        val sortedLists = lists.toList().sortedWith(compareBy<Pair<String, ExpandableSearchList>> { (name, _) ->
            when (ProviderHealthHelper.getHealth(name)) {
                ProviderHealthHelper.HealthStatus.ONLINE -> 0
                ProviderHealthHelper.HealthStatus.UNKNOWN -> 1
                ProviderHealthHelper.HealthStatus.DEGRADED -> 2
                ProviderHealthHelper.HealthStatus.OFFLINE -> 3
            }
        }.thenBy { (name, _) ->
            GhostScanner.getHealth(name)?.latencyMs ?: Long.MAX_VALUE
        })
        val nestedList = sortedLists.map { it.second.list }

        // I do it this way to move the relevant search results to the top
        var index = 0
        while (true) {
            var added = 0
            for (sublist in nestedList) {
                if (sublist.size > index) {
                    list.add(sublist[index])
                    added++
                }
            }
            if (added == 0) break
            index++
        }

        val isHorizontal = lists.values.any { it.isHorizontalImages }
        return ExpandableSearchList(list, 1, false, isHorizontal)
    }

    private fun search(
        query: String,
        providersActive: Set<String>,
        ignoreSettings: Boolean = false,
        isQuickSearch: Boolean = false,
    ) =
        viewModelScope.launchSafe {
            val currentIndex = currentSearchIndex
            if (query.length <= 1) {
                clearSearch()
                return@launchSafe
            }

            if (!isQuickSearch) {
                val key = query.hashCode().toString()
                setKey(
                    "$currentAccount/$SEARCH_HISTORY_KEY",
                    key,
                    SearchHistoryItem(
                        searchedAt = System.currentTimeMillis(),
                        searchText = query,
                        type = emptyList(), // TODO implement tv type
                        key = key,
                    )
                )
            }

            _searchResponse.postValue(Resource.Loading())
            _currentSearch.postValue(emptyMap())
            expandableSearches.clear()

            // Regenerate provider health states so prior search misses do not brand providers unhealthy
            ProviderHealthHelper.onNewSearchStarted()
            GhostScanner.regenerateForNewSearch()

            lastQuery = query

            withContext(Dispatchers.IO) { // This interrupts UI otherwise
                val concurrency = if (Globals.isLayout(Globals.TV or Globals.EMULATOR)) 5 else 12
                GhostScanner.sortRepos(repos).filter { a ->
                    (ignoreSettings || (providersActive.isEmpty() || providersActive.contains(a.name))) && (!isQuickSearch || a.hasQuickSearch)
                }.amap(concurrency) { a -> // Bounded parallelism keeps TV UI smooth at 60fps
                    val t0 = System.currentTimeMillis()
                    val search = if (isQuickSearch) a.quickSearch(query) else a.search(query, 1)
                    val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                    if (currentSearchIndex != currentIndex) return@amap
                    if (search is Resource.Success) {
                        val searchValue = search.value
                        ProviderHealthHelper.recordResult(a.name, success = true)
                        GhostScanner.recordSearchLatency(a.name, elapsed, isSuccess = true)
                        expandableSearches[a.name] =
                            ExpandableSearchList(
                                searchValue.items,
                                1,
                                searchValue.hasNext,
                                searchValue.isHorizontalImages
                            )
                    } else if (search is Resource.Failure) {
                        ProviderHealthHelper.recordResult(a.name, success = false)
                        GhostScanner.recordSearchLatency(a.name, elapsed, isSuccess = false)
                    }

                    _currentSearch.postValue(expandableSearches)
                }

                if (currentSearchIndex != currentIndex) return@withContext // this should prevent rewrite of existing data bug

                _currentSearch.postValue(expandableSearches)
                val list = bundleSearch(expandableSearches)

                _searchResponse.postValue(Resource.Success(list))
            }
        }
}
