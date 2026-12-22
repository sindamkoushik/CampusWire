package com.globaledunews.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.SourceType
import com.globaledunews.data.local.entity.VerificationStatus
import com.globaledunews.data.preferences.UserPreferences
import com.globaledunews.data.preferences.UserPreferencesRepository
import com.globaledunews.data.repository.NewsRepository
import com.globaledunews.util.NetworkMonitor
import com.globaledunews.util.NetworkStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class FeedCategoryTab(val label: String) {
    ALL("All"),
    UNIVERSITIES("Universities"),
    SCHOOLS("Schools"),
    GOVT_EDU("Govt/Edu"),
    RESEARCH("Research"),
    GLOBAL("Global")
}

data class FeedUiState(
    val articles: List<ArticleEntity> = emptyList(),
    val bookmarkedIds: Set<String> = emptySet(),
    val selectedTab: FeedCategoryTab = FeedCategoryTab.ALL,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val networkStatus: NetworkStatus = NetworkStatus(isOnline = true, isMetered = false),
    val preferences: UserPreferences = UserPreferences(),
    val pageSize: Int = 20
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FeedViewModel @Inject constructor(
    private val repository: NewsRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val selectedTab = MutableStateFlow(FeedCategoryTab.ALL)
    private val searchQuery = MutableStateFlow("")
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val visibleLimit = MutableStateFlow(20)

    private val rawArticles = searchQuery.flatMapLatest { q ->
        if (q.isBlank()) repository.observeFeed(limit = 200) else repository.searchArticles(q)
    }

    val uiState: StateFlow<FeedUiState> = combine(
        rawArticles,
        repository.observeBookmarkedIds(),
        selectedTab,
        searchQuery,
        isRefreshing,
        errorMessage,
        networkMonitor.statusFlow,
        preferencesRepository.preferencesFlow,
        visibleLimit
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allArticles = values[0] as List<ArticleEntity>
        @Suppress("UNCHECKED_CAST")
        val bookmarks = (values[1] as List<String>).toSet()
        val tab = values[2] as FeedCategoryTab
        val query = values[3] as String
        val refreshing = values[4] as Boolean
        val error = values[5] as String?
        val net = values[6] as NetworkStatus
        val prefs = values[7] as UserPreferences
        val limit = values[8] as Int

        val filtered = filterArticles(allArticles, tab, prefs).take(limit)

        FeedUiState(
            articles = filtered,
            bookmarkedIds = bookmarks,
            selectedTab = tab,
            searchQuery = query,
            isRefreshing = refreshing,
            errorMessage = error,
            networkStatus = net,
            preferences = prefs,
            pageSize = limit
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FeedUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSourcesSeeded()
            if (networkMonitor.currentStatus().isOnline) {
                refresh()
            }
            // Live foreground auto-refresh every 5 minutes using ETag/If-Modified-Since
            while (isActive) {
                delay(AUTO_REFRESH_INTERVAL_MS)
                if (networkMonitor.currentStatus().isOnline && !isRefreshing.value) {
                    refresh()
                }
            }
        }
    }

    fun selectTab(tab: FeedCategoryTab) {
        selectedTab.value = tab
        visibleLimit.value = 20
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun loadMore() {
        visibleLimit.value += 20
    }

    fun toggleBookmark(articleId: String) {
        viewModelScope.launch { repository.toggleBookmark(articleId) }
    }

    fun updateFilters(
        regions: Set<String>,
        countries: Set<String>,
        languages: Set<String>,
        institutionTypes: Set<String>,
        verifiedOnly: Boolean
    ) {
        viewModelScope.launch {
            preferencesRepository.updateFilters(regions, countries, languages, institutionTypes, verifiedOnly)
        }
    }

    fun refresh() {
        if (!networkMonitor.currentStatus().isOnline) {
            errorMessage.value = "You are offline. Showing cached news."
            return
        }
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            runCatching {
                val report = repository.refreshNews()
                if (report.fetchedCount == 0 && report.failedSources.isNotEmpty()) {
                    errorMessage.value = "Some sources could not be reached. Showing cached items."
                }
            }.onFailure { ex ->
                errorMessage.value = ex.localizedMessage ?: "Unable to refresh feeds."
            }
            isRefreshing.value = false
        }
    }

    fun clearError() {
        errorMessage.value = null
    }

    companion object {
        private const val AUTO_REFRESH_INTERVAL_MS = 5 * 60 * 1000L
        internal fun filterArticles(
            articles: List<ArticleEntity>,
            tab: FeedCategoryTab,
            prefs: UserPreferences
        ): List<ArticleEntity> {
            return articles.filter { a ->
                val tabMatches = when (tab) {
                    FeedCategoryTab.ALL -> true
                    FeedCategoryTab.UNIVERSITIES -> a.sourceType == SourceType.UNIVERSITY
                    FeedCategoryTab.SCHOOLS -> a.sourceType == SourceType.SCHOOL ||
                        a.categoryTags.any { it.equals("Exam Results", true) }
                    FeedCategoryTab.GOVT_EDU -> a.sourceType == SourceType.GOVT ||
                        a.categoryTags.any { it.equals("Policy", true) || it.equals("Accreditation", true) }
                    FeedCategoryTab.RESEARCH -> a.sourceType == SourceType.RESEARCH ||
                        a.categoryTags.any { it.equals("Research", true) }
                    FeedCategoryTab.GLOBAL -> a.region.equals("Global", true) || a.country == "GLOBAL"
                }

                val regionMatches = prefs.selectedRegions.isEmpty() ||
                    a.region in prefs.selectedRegions || a.region == "Global"
                val countryMatches = prefs.selectedCountries.isEmpty() ||
                    a.country in prefs.selectedCountries
                val langMatches = prefs.selectedLanguages.isEmpty() ||
                    a.language in prefs.selectedLanguages
                val typeMatches = prefs.selectedInstitutionTypes.isEmpty() ||
                    a.sourceType.name in prefs.selectedInstitutionTypes
                val verificationMatches = !prefs.verifiedOnlyFilter ||
                    a.verificationStatus == VerificationStatus.VERIFIED

                tabMatches && regionMatches && countryMatches && langMatches && typeMatches && verificationMatches
            }
        }
    }
}
