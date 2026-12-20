package com.ynews.client.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ynews.client.data.model.CommentNode
import com.ynews.client.data.model.Story
import com.ynews.client.data.repository.HnRepository
import com.ynews.client.domain.CommentTreeFlattener
import com.ynews.client.domain.FlattenedComment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StoryDetailUiState(
    val story: Story? = null,
    val flattenedComments: List<FlattenedComment> = emptyList(),
    val collapsedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

class StoryDetailViewModel(
    private val storyId: Long,
    private val repository: HnRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StoryDetailUiState())
    val uiState: StateFlow<StoryDetailUiState> = _uiState.asStateFlow()

    private var rawComments: List<CommentNode> = emptyList()
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            val cached = repository.getCachedStory(storyId)
            if (cached != null) {
                _uiState.update { state ->
                    if (state.story == null) state.copy(story = cached) else state
                }
            }
        }
        loadThread(forceRefresh = false, asRefresh = false)
    }

    fun refresh() {
        loadThread(forceRefresh = true, asRefresh = true)
    }

    fun retry() {
        loadThread(forceRefresh = true, asRefresh = false)
    }

    fun toggleCollapse(commentId: Long) {
        _uiState.update { state ->
            val updated = if (commentId in state.collapsedIds) {
                state.collapsedIds - commentId
            } else {
                state.collapsedIds + commentId
            }
            state.copy(
                collapsedIds = updated,
                flattenedComments = CommentTreeFlattener.flatten(rawComments, updated),
            )
        }
    }

    fun collapseAllTopLevel() {
        val topLevelIds = rawComments.map { it.id }.toSet()
        _uiState.update { state ->
            state.copy(
                collapsedIds = topLevelIds,
                flattenedComments = CommentTreeFlattener.flatten(rawComments, topLevelIds),
            )
        }
    }

    fun expandAll() {
        _uiState.update { state ->
            state.copy(
                collapsedIds = emptySet(),
                flattenedComments = CommentTreeFlattener.flatten(rawComments, emptySet()),
            )
        }
    }

    private fun loadThread(forceRefresh: Boolean, asRefresh: Boolean) {
        loadJob?.cancel()
        _uiState.update { state ->
            state.copy(
                isLoading = !asRefresh && rawComments.isEmpty(),
                isRefreshing = asRefresh,
                errorMessage = null,
            )
        }

        loadJob = viewModelScope.launch {
            try {
                val thread = repository.fetchStoryThread(
                    storyId = storyId,
                    forceRefresh = forceRefresh,
                )
                rawComments = thread.comments
                _uiState.update { state ->
                    state.copy(
                        story = thread.story,
                        flattenedComments = CommentTreeFlattener.flatten(
                            roots = rawComments,
                            collapsedIds = state.collapsedIds,
                        ),
                        isLoading = false,
                        isRefreshing = false,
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
                        errorMessage = t.message ?: "Could not load comments.",
                    )
                }
            }
        }
    }
}
