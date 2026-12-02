package co.bitfuse.connecthub.feature.userprofile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.bitfuse.connecthub.core.navigation.MainRoute
import co.bitfuse.connecthub.domain.usecase.BookmarkPostUseCase
import co.bitfuse.connecthub.domain.usecase.LikePostUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveUserPostsUseCase
import co.bitfuse.connecthub.domain.usecase.OpenConversationUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveUserUseCase
import co.bitfuse.connecthub.domain.usecase.RefreshUserUseCase
import co.bitfuse.connecthub.domain.usecase.ToggleFollowUseCase
import co.bitfuse.connecthub.feature.feed.toUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Someone else's profile (step 8A, a new screen: the fake era had only "my"
 * profile). The user id comes from the route ("user/{userId}") through
 * SavedStateHandle, so it survives process death.
 *
 * Shown from the cache first (a profile visited before opens instantly),
 * then refreshed: GET /users/{id} answers as THIS viewer sees it
 * (isFollowing, followsYou), and a blocked person answers 404.
 */
@HiltViewModel
class UserProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeUserUseCase: ObserveUserUseCase,
    private val observeUserPostsUseCase: ObserveUserPostsUseCase,
    private val refreshUserUseCase: RefreshUserUseCase,
    private val toggleFollowUseCase: ToggleFollowUseCase,
    private val likePostUseCase: LikePostUseCase,
    private val bookmarkPostUseCase: BookmarkPostUseCase,
    private val openConversationUseCase: OpenConversationUseCase,
) : ViewModel() {

    private val userId: String = savedStateHandle.get<String>(MainRoute.UserProfile.userIdArg).orEmpty()

    private val _uiState = MutableStateFlow(UserProfileUiState())
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    init {
        observe()
        refresh()
    }

    fun refresh() {
        if (userId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            runCatching { refreshUserUseCase(userId) }
                .onSuccess { _uiState.update { it.copy(isLoading = false) } }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = throwable.message ?: "Unable to load this profile")
                    }
                }
        }
    }

    private val openChatChannel = Channel<String>(Channel.BUFFERED)

    /** Step 8B: the chat to open (Message button). */
    val openChat = openChatChannel.receiveAsFlow()

    fun message() {
        if (_uiState.value.isOpeningChat) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOpeningChat = true, errorMessage = null) }
            runCatching { openConversationUseCase(userId) }
                .onSuccess { conversationId -> openChatChannel.send(conversationId) }
                .onFailure { throwable -> _uiState.update { it.copy(errorMessage = throwable.message ?: "Unable to open the chat") } }
            _uiState.update { it.copy(isOpeningChat = false) }
        }
    }

    fun toggleFollow() {
        if (_uiState.value.isUpdatingFollow) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingFollow = true, errorMessage = null) }
            runCatching { toggleFollowUseCase(userId) }
                .onFailure { throwable ->
                    _uiState.update { it.copy(errorMessage = throwable.message ?: "Unable to update follow") }
                }
            _uiState.update { it.copy(isUpdatingFollow = false) }
        }
    }

    fun likePost(postId: String) {
        viewModelScope.launch {
            runCatching { likePostUseCase(postId) }
                .onFailure { throwable -> _uiState.update { it.copy(errorMessage = throwable.message) } }
        }
    }

    fun bookmarkPost(postId: String) {
        viewModelScope.launch {
            runCatching { bookmarkPostUseCase(postId) }
                .onFailure { throwable -> _uiState.update { it.copy(errorMessage = throwable.message) } }
        }
    }

    private fun observe() {
        if (userId.isBlank()) return
        viewModelScope.launch {
            observeUserUseCase(userId)
                .catch { throwable -> _uiState.update { it.copy(isLoading = false, errorMessage = throwable.message) } }
                .collect { user ->
                    _uiState.update { it.copy(user = user, isLoading = it.isLoading && user == null) }
                }
        }
        viewModelScope.launch {
            observeUserPostsUseCase(userId)
                .catch { throwable -> _uiState.update { it.copy(errorMessage = throwable.message) } }
                .collect { posts -> _uiState.update { it.copy(posts = posts.map { post -> post.toUiModel() }) } }
        }
    }
}
