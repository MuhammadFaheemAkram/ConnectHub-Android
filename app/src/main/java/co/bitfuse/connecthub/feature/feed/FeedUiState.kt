package co.bitfuse.connecthub.feature.feed

import co.bitfuse.connecthub.domain.model.FeedScope

data class FeedUiState(
    /** Step 8A: "For you" (everyone) or "Following". */
    val scope: FeedScope = FeedScope.Everyone,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val posts: List<PostUiModel> = emptyList(),
    val errorMessage: String? = null,
    val canLoadMore: Boolean = false,
)
