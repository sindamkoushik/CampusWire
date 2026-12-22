package com.globaledunews.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.repository.NewsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUiState(
    val article: ArticleEntity? = null,
    val clusteredSources: List<ArticleEntity> = emptyList(),
    val isBookmarked: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: NewsRepository
) : ViewModel() {

    private val articleId: String = checkNotNull(savedStateHandle["articleId"])

    private val articleFlow = repository.observeArticle(articleId)
    private val clusterFlow = articleFlow.flatMapLatest { article ->
        if (article != null) repository.observeCluster(article.duplicateGroupId) else flowOf(emptyList())
    }

    val uiState: StateFlow<DetailUiState> = combine(
        articleFlow,
        clusterFlow,
        repository.observeBookmarkedIds()
    ) { article, cluster, bookmarks ->
        DetailUiState(
            article = article,
            clusteredSources = cluster,
            isBookmarked = article != null && article.id in bookmarks
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState())

    fun toggleBookmark() {
        viewModelScope.launch { repository.toggleBookmark(articleId) }
    }

    fun toggleReadStatus() {
        val current = uiState.value.article ?: return
        viewModelScope.launch { repository.markAsRead(current.id, !current.isRead) }
    }
}
