package co.bitfuse.connecthub.feature.createpost

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import co.bitfuse.connecthub.core.designsystem.component.PhotoPickerButtons
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubButton
import kotlinx.coroutines.flow.collectLatest

@Composable
fun CreatePostScreen(
    onPostCreated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreatePostViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                CreatePostEffect.NavigateBack -> onPostCreated()
                is CreatePostEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier,
    ) { innerPadding ->
        CreatePostContent(
            uiState = uiState,
            onContentChange = viewModel::onContentChange,
            onPhotoPicked = { uri -> viewModel.onPhotoPicked(uri.toString()) },
            onRemovePhoto = viewModel::removePhoto,
            onRetryPhoto = viewModel::retryPhoto,
            onSubmit = viewModel::submit,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
fun CreatePostContent(
    uiState: CreatePostUiState,
    onContentChange: (String) -> Unit,
    onPhotoPicked: (Uri) -> Unit,
    onRemovePhoto: () -> Unit,
    onRetryPhoto: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = uiState.content,
            onValueChange = onContentChange,
            label = { Text(text = "What would you like to share?") },
            supportingText = uiState.contentError?.let { message ->
                { Text(text = message) }
            },
            isError = uiState.contentError != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        )
        Text(
            text = "${uiState.content.length}/280",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PostPhoto(
            photo = uiState.photo,
            onRemove = onRemovePhoto,
            onRetry = onRetryPhoto,
        )
        if (uiState.photo == PhotoUploadState.None) {
            PhotoPickerButtons(onPicked = onPhotoPicked, enabled = !uiState.isSubmitting)
        }
        uiState.generalError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        ConnectHubButton(
            text = "Post",
            onClick = onSubmit,
            enabled = uiState.canSubmit,
            isLoading = uiState.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The picked photo: the local preview at once, a spinner while it uploads, retry on failure. */
@Composable
private fun PostPhoto(
    photo: PhotoUploadState,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
) {
    val preview = photo.previewUri ?: return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
    ) {
        AsyncImage(
            model = preview,
            contentDescription = "Selected photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        if (photo is PhotoUploadState.Uploading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
        FilledTonalIconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            Icon(Icons.Outlined.Close, contentDescription = "Remove photo")
        }
    }
    when (photo) {
        is PhotoUploadState.Uploading -> Text(
            text = "Uploading photo...",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        is PhotoUploadState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = photo.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) { Text("Retry") }
        }
        else -> Unit
    }
}

