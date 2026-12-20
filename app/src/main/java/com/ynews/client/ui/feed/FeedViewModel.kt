package com.ynews.client.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ynews.client.data.model.FeedType
import com.ynews.client.data.model.Story
import com.ynews.client.data.repository.HnRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedUiState(
    val selectedFeed: FeedType = FeedType.TOP,
    val stories: List<Story> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val errorMessage: String? = null,
)

class FeedViewModel(
    private val repository: HnRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private var currentPage = 0
    private var loadJob: Job? = null

    init {
        loadInitial(feed = FeedType.TOP, forceRefresh = false)
    }

    fun selectFeed(feed: FeedType) {
        val current = _uiState.value
        if (feed == current.selectedFeed && (current.stories.isNotEmpty() || current.isLoading)) {
            return
        }
        loadInitial(feed = feed, forceRefresh = false)
    }

    fun refresh() {
        loadInitial(feed = _uiState.value.selectedFeed, forceRefresh = true, asRefresh = true)
    }

    fun retry() {
        val current = _uiState.value
        loadInitial(
            feed = current.selectedFeed,
            forceRefresh = current.stories.isNotEmpty(),
        )
    }

    fun loadNextPage() {
        val snapshot = _uiState.value
        if (snapshot.isLoading || snapshot.isRefreshing || snapshot.isLoadingMore || !snapshot.hasMore) {
            return
        }

        val feed = snapshot.selectedFeed
        val nextPage = currentPage + 1
        _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }

        loadJob = viewModelScope.launch {
            try {
                val result = repository.fetchFeedPage(feed = feed, page = nextPage)
                currentPage = nextPage
                _uiState.update { state ->
                    val existingIds = state.stories.asSequence().map { it.id }.toHashSet()
                    val merged = state.stories + result.stories.filter { it.id !in existingIds }
                    state.copy(
                        stories = merged,
                        isLoadingMore = false,
                        hasMore = result.hasMore,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update { state ->
                    state.copy(
                        isLoadingMore = false,
                        errorMessage = t.message ?: "Failed to load more stories.",
                    )
                }
            }
        }
    }

    private fun loadInitial(
        feed: FeedType,
        forceRefresh: Boolean,
        asRefresh: Boolean = false,
    ) {
        loadJob?.cancel()
        currentPage = 0
        _uiState.update { state ->
            state.copy(
                selectedFeed = feed,
                stories = if (asRefresh) state.stories else emptyList(),
                isLoading = !asRefresh,
                isRefreshing = asRefresh,
                isLoadingMore = false,
                hasMore = true,
                errorMessage = null,
            )
        }

        loadJob = viewModelScope.launch {
            try {
                val result = repository.fetchFeedPage(
                    feed = feed,
                    page = 0,
                    forceRefresh = forceRefresh,
                )
                _uiState.update { state ->
                    state.copy(
                        stories = result.stories,
                        isLoading = false,
                        isRefreshing = false,
                        hasMore = result.hasMore,
                        errorMessage = null,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = t.message ?: "Could not load Hacker News stories.",
                    )
                }
            }
        }
    }
}
