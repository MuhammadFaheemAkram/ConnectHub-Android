package co.bitfuse.connecthub.feature.userprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubAvatar
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubEmptyState
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubErrorState
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubLoadingState
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubPostCard
import co.bitfuse.connecthub.domain.model.User
import co.bitfuse.connecthub.feature.feed.PostUiModel
import co.bitfuse.connecthub.feature.profile.ProfileStats

@Composable
fun UserProfileRoute(
    onOpenChat: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UserProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Step 8B: "Message" finds or creates the chat, then opens it.
    LaunchedEffect(viewModel) {
        viewModel.openChat.collect { conversationId -> onOpenChat(conversationId) }
    }
    UserProfileScreen(
        uiState = uiState,
        onToggleFollow = viewModel::toggleFollow,
        onRetry = viewModel::refresh,
        onOpenPost = onOpenPost,
        onOpenComments = onOpenComments,
        onLikePost = viewModel::likePost,
        onBookmarkPost = viewModel::bookmarkPost,
        onEditProfile = onEditProfile,
        onMessage = viewModel::message,
        modifier = modifier,
    )
}

@Composable
fun UserProfileScreen(
    uiState: UserProfileUiState,
    onToggleFollow: () -> Unit,
    onRetry: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onLikePost: (String) -> Unit,
    onBookmarkPost: (String) -> Unit,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier,
    onMessage: () -> Unit = {},
) {
    val user = uiState.user
    when {
        user == null && uiState.isLoading -> ConnectHubLoadingState(message = "Loading profile", modifier = modifier.fillMaxSize())
        user == null -> ConnectHubErrorState(
            title = "Profile unavailable",
            message = uiState.errorMessage ?: "This profile could not be loaded.",
            onRetry = onRetry,
            modifier = modifier.fillMaxSize(),
        )
        else -> LazyColumn(
            modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                UserProfileHeader(
                    user = user,
                    isUpdatingFollow = uiState.isUpdatingFollow,
                    onToggleFollow = onToggleFollow,
                    onEditProfile = onEditProfile,
                    onMessage = onMessage,
                    isOpeningChat = uiState.isOpeningChat,
                )
            }
            uiState.errorMessage?.let { message ->
                item {
                    Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            item {
                Text(text = "Posts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (uiState.posts.isEmpty()) {
                item {
                    ConnectHubEmptyState(
                        title = "No posts yet",
                        message = "${user.name} hasn't posted anything yet.",
                        icon = Icons.AutoMirrored.Outlined.Article,
                    )
                }
            } else {
                items(items = uiState.posts, key = { it.id }) { post ->
                    UserPostCard(post, onOpenPost, onOpenComments, onLikePost, onBookmarkPost)
                }
            }
        }
    }
}

@Composable
private fun UserProfileHeader(
    user: User,
    isUpdatingFollow: Boolean,
    onToggleFollow: () -> Unit,
    onEditProfile: () -> Unit,
    onMessage: () -> Unit,
    isOpeningChat: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ConnectHubAvatar(name = user.name, size = 84.dp, imageUrl = user.avatarUrl.ifBlank { null })
        Text(text = user.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(text = "@${user.handle}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        if (user.followsYou) {
            AssistChip(onClick = {}, label = { Text("Follows you") })
        }
        if (user.bio.isNotBlank()) {
            Text(text = user.bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ProfileStats(user = user)
        if (user.isMe) {
            OutlinedButton(onClick = onEditProfile) { Text("Edit profile") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (user.isFollowing) {
                    OutlinedButton(onClick = onToggleFollow, enabled = !isUpdatingFollow) { Text("Following") }
                } else {
                    Button(onClick = onToggleFollow, enabled = !isUpdatingFollow) {
                        Text(if (user.followsYou) "Follow back" else "Follow")
                    }
                }
                OutlinedButton(onClick = onMessage, enabled = !isOpeningChat) { Text("Message") }
            }
        }
    }
}

@Composable
private fun UserPostCard(
    post: PostUiModel,
    onOpenPost: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onLikePost: (String) -> Unit,
    onBookmarkPost: (String) -> Unit,
) {
    ConnectHubPostCard(
        authorName = post.authorName,
        authorHeadline = post.authorHeadline,
        timeAgo = post.timeAgo,
        content = post.content,
        imageUrl = post.imageUrl,
        authorAvatarUrl = post.authorAvatarUrl,
        likeCount = post.likeCount,
        commentCount = post.commentCount,
        isLiked = post.isLiked,
        isBookmarked = post.isBookmarked,
        onClick = { onOpenPost(post.id) },
        onLikeClick = { onLikePost(post.id) },
        onBookmarkClick = { onBookmarkPost(post.id) },
        onCommentsClick = { onOpenComments(post.id) },
        modifier = Modifier.fillMaxWidth(),
    )
}
