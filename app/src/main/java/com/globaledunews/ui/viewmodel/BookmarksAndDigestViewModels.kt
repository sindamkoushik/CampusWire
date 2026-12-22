package com.globaledunews.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.preferences.ThemeMode
import com.globaledunews.data.preferences.UserPreferences
import com.globaledunews.data.preferences.UserPreferencesRepository
import com.globaledunews.data.repository.NewsRepository
import com.globaledunews.worker.DailyDigestWorker
import com.globaledunews.worker.NewsSyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val repository: NewsRepository
) : ViewModel() {
    val bookmarkedArticles: StateFlow<List<ArticleEntity>> =
        repository.observeBookmarkedArticles()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun removeBookmark(articleId: String) {
        viewModelScope.launch { repository.toggleBookmark(articleId) }
    }
}

@HiltViewModel
class DailyDigestViewModel @Inject constructor(
    repository: NewsRepository
) : ViewModel() {
    val digestArticles: StateFlow<List<ArticleEntity>> =
        repository.observeDailyDigest()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> =
        preferencesRepository.preferencesFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    fun completeOnboarding(regions: Set<String>, languages: Set<String>) {
        viewModelScope.launch { preferencesRepository.completeOnboarding(regions, languages) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setTextScale(scale: Float) {
        viewModelScope.launch { preferencesRepository.setTextScale(scale) }
    }

    fun updateSyncSettings(intervalHours: Int, wifiOnly: Boolean, lowBandwidth: Boolean, downloadMode: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSyncSettings(intervalHours, wifiOnly, lowBandwidth, downloadMode)
            NewsSyncWorker.schedule(context, intervalHours, wifiOnly)
        }
    }

    fun updateNotificationSettings(
        breaking: Boolean,
        digest: Boolean,
        policy: Boolean,
        digestHour: Int,
        quietStart: Int,
        quietEnd: Int
    ) {
        viewModelScope.launch {
            preferencesRepository.setNotificationSettings(breaking, digest, policy, digestHour, quietStart, quietEnd)
            if (digest) DailyDigestWorker.schedule(context, digestHour)
        }
    }
}
