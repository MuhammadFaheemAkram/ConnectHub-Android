package co.bitfuse.connecthub.feature.createpost

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.bitfuse.connecthub.domain.model.ImagePurpose
import co.bitfuse.connecthub.domain.usecase.CreatePostUseCase
import co.bitfuse.connecthub.domain.usecase.UploadImageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Create a post (step 8B: with a photo from the gallery or the camera).
 * Picking a photo starts its upload at once; Post sends the text with the
 * photo's mediaId. The server returns the post with the photo's URLs.
 */
@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val createPostUseCase: CreatePostUseCase,
    private val uploadImageUseCase: UploadImageUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<CreatePostEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    private var uploadJob: Job? = null

    fun onContentChange(content: String) {
        _uiState.update { it.copy(content = content.take(280), contentError = null, generalError = null) }
    }

    fun onPhotoPicked(contentUri: String) {
        uploadJob?.cancel() // a newer pick replaces an upload still running
        _uiState.update { it.copy(photo = PhotoUploadState.Uploading(contentUri), generalError = null) }
        uploadJob = viewModelScope.launch {
            runCatching { uploadImageUseCase(contentUri, ImagePurpose.Post) }
                .onSuccess { image ->
                    _uiState.update { it.copy(photo = PhotoUploadState.Ready(contentUri, image.mediaId, image.url)) }
                }
                .onFailure { throwable ->
                    if (throwable is kotlinx.coroutines.CancellationException) throw throwable
                    _uiState.update {
                        it.copy(photo = PhotoUploadState.Failed(contentUri, throwable.message ?: "The photo couldn't be uploaded"))
                    }
                }
        }
    }

    fun retryPhoto() {
        val failed = _uiState.value.photo as? PhotoUploadState.Failed ?: return
        onPhotoPicked(failed.localUri)
    }

    fun removePhoto() {
        uploadJob?.cancel()
        _uiState.update { it.copy(photo = PhotoUploadState.None) }
    }

    fun submit() {
        val state = _uiState.value
        val contentError = when {
            state.content.isBlank() -> "Post text is required"
            state.content.length > 280 -> "Post must be 280 characters or less"
            else -> null
        }
        if (contentError != null) {
            _uiState.update { it.copy(contentError = contentError, generalError = null) }
            return
        }
        if (!state.canSubmit) return
        val mediaId = (state.photo as? PhotoUploadState.Ready)?.mediaId

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, generalError = null) }
            runCatching { createPostUseCase(content = state.content, mediaId = mediaId) }
                .onSuccess {
                    _uiState.update { CreatePostUiState() }
                    effectChannel.send(CreatePostEffect.NavigateBack)
                }
                .onFailure { throwable ->
                    val message = throwable.message ?: "Unable to create post"
                    _uiState.update { it.copy(isSubmitting = false, generalError = message) }
                    effectChannel.send(CreatePostEffect.ShowSnackbar(message))
                }
        }
    }
}
