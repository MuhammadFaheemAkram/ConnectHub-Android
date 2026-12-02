package co.bitfuse.connecthub.feature.userprofile

import co.bitfuse.connecthub.domain.model.User
import co.bitfuse.connecthub.feature.feed.PostUiModel

data class UserProfileUiState(
    val isLoading: Boolean = true,
    val user: User? = null,
    val posts: List<PostUiModel> = emptyList(),
    val isUpdatingFollow: Boolean = false,
    val isOpeningChat: Boolean = false,
    val errorMessage: String? = null,
)
