package co.bitfuse.connecthub.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.usecase.BookmarkPostUseCase
import co.bitfuse.connecthub.domain.usecase.LikePostUseCase
import co.bitfuse.connecthub.domain.usecase.LoadMoreFeedUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveFeedUseCase
import co.bitfuse.connecthub.domain.usecase.RefreshFeedUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The home feed (step 8A: from the API). The CACHE is the source of truth for
 * the screen: Room's Flow drives the list, and refresh / load more only write
 * into the cache. So the last feed shows instantly, also offline.
 *
 * Switching between "For you" and "Following" switches which cached feed is
 * observed (flatMapLatest) and refreshes the newly selected one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FeedViewModel @Inject constructor(
    private val observeFeedUseCase: ObserveFeedUseCase,
    private val refreshFeedUseCase: RefreshFeedUseCase,
    private val loadMoreFeedUseCase: LoadMoreFeedUseCase,
    private val likePostUseCase: LikePostUseCase,
    private val bookmarkPostUseCase: BookmarkPostUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState(isLoading = true))
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private val scope = MutableStateFlow(FeedScope.Everyone)
    private val refreshedScopes = mutableSetOf<FeedScope>()

    init {
        observeCachedFeed()
        refresh()
    }

    fun selectScope(newScope: FeedScope) {
        if (newScope == scope.value) return
        scope.value = newScope
        _uiState.update { it.copy(scope = newScope, errorMessage = null, canLoadMore = false) }
        refresh()
    }

    fun refresh() {
        val current = scope.value
        viewModelScope.launch {
            val hasPosts = _uiState.value.posts.isNotEmpty()
            _uiState.update {
                it.copy(isLoading = !hasPosts, isRefreshing = hasPosts, errorMessage = null)
            }
            runCatching { refreshFeedUseCase(current) }
                .onSuccess { hasMore ->
                    refreshedScopes += current
                    if (scope.value == current) {
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false, canLoadMore = hasMore) }
                    }
                }
                .onFailure { throwable ->
                    refreshedScopes += current
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = throwable.message ?: "Unable to refresh feed",
                        )
                    }
                }
        }
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoadingMore || !state.canLoadMore) return
        val current = scope.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
            runCatching { loadMoreFeedUseCase(current) }
                .onSuccess { hasMore ->
                    _uiState.update { it.copy(isLoadingMore = false, canLoadMore = hasMore) }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(isLoadingMore = false, errorMessage = throwable.message ?: "Unable to load more posts")
                    }
                }
        }
    }

    fun likePost(postId: String) {
        viewModelScope.launch {
            runCatching { likePostUseCase(postId) }
                .onFailure { throwable ->
                    _uiState.update { it.copy(errorMessage = throwable.message ?: "Unable to update like") }
                }
        }
    }

    fun bookmarkPost(postId: String) {
        viewModelScope.launch {
            runCatching { bookmarkPostUseCase(postId) }
                .onFailure { throwable ->
                    _uiState.update { it.copy(errorMessage = throwable.message ?: "Unable to update bookmark") }
                }
        }
    }

    private fun observeCachedFeed() {
        viewModelScope.launch {
            scope
                .flatMapLatest { selected -> observeFeedUseCase(selected) }
                .catch { throwable ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = throwable.message ?: "Unable to read cached feed")
                    }
                }
                .collect { posts ->
                    _uiState.update { state ->
                        state.copy(
                            posts = posts.map { it.toUiModel() },
                            // Keep the spinner only while the very first refresh of this feed runs.
                            isLoading = posts.isEmpty() && scope.value !in refreshedScopes && state.isLoading,
                        )
                    }
                }
        }
    }
}
