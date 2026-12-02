package co.bitfuse.connecthub.feature.chatdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubAvatar
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubEmptyState
import co.bitfuse.connecthub.core.designsystem.component.ConnectHubLoadingState

@Composable
fun ChatDetailRoute(
    conversationId: String,
    modifier: Modifier = Modifier,
    onOpenUser: (String) -> Unit = {},
    viewModel: ChatDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(conversationId) {
        viewModel.load(conversationId)
    }
    // Step 8B: "this chat is on screen" only while it really is (not behind
    // another screen, not with the app in the background).
    LifecycleStartEffect(conversationId) {
        viewModel.onVisible(conversationId)
        onStopOrDispose { viewModel.onHidden(conversationId) }
    }

    ChatDetailScreen(
        uiState = uiState,
        onDraftChange = viewModel::onDraftChange,
        onSend = viewModel::send,
        onRetry = viewModel::retry,
        onLoadOlder = viewModel::loadOlder,
        onToggleMute = viewModel::toggleMute,
        onOpenUser = onOpenUser,
        modifier = modifier,
    )
}

@Composable
fun ChatDetailScreen(
    uiState: ChatDetailUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (String) -> Unit = {},
    onLoadOlder: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onOpenUser: (String) -> Unit = {},
) {
    val listState = rememberLazyListState()
    // Follow the newest message (sent or received) to the bottom.
    LaunchedEffect(uiState.messages.lastOrNull()?.id) {
        if (uiState.messages.isNotEmpty()) listState.animateScrollToItem(uiState.messages.size)
    }

    Column(modifier = modifier.fillMaxSize()) {
        ChatHeader(uiState = uiState, onToggleMute = onToggleMute, onOpenUser = onOpenUser)
        HorizontalDivider()
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                uiState.isLoading -> ConnectHubLoadingState(message = "Loading messages", modifier = Modifier.weight(1f))
                uiState.messages.isEmpty() -> ConnectHubEmptyState(
                    title = "No messages",
                    message = "Say hi to ${uiState.participantName.ifBlank { "them" }}.",
                    icon = Icons.Outlined.ChatBubbleOutline,
                    modifier = Modifier.weight(1f),
                )
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (uiState.canLoadOlder) {
                        item(key = "older") {
                            TextButton(onClick = onLoadOlder, enabled = !uiState.isLoadingOlder, modifier = Modifier.fillMaxWidth()) {
                                Text(if (uiState.isLoadingOlder) "Loading..." else "Load earlier messages")
                            }
                        }
                    }
                    items(items = uiState.messages, key = { it.clientMessageId }) { message ->
                        MessageBubble(message = message, onRetry = onRetry)
                    }
                }
            }
        }
        if (uiState.isTyping) {
            Text(
                text = "${uiState.participantName.ifBlank { "They are" }} is typing...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, bottom = 4.dp),
            )
        }
        uiState.errorMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = uiState.draft,
                onValueChange = onDraftChange,
                label = { Text(text = "Message") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
            )
            IconButton(onClick = onSend, enabled = uiState.canSend) {
                Icon(imageVector = Icons.AutoMirrored.Outlined.Send, contentDescription = "Send message")
            }
        }
    }
}

@Composable
private fun ChatHeader(uiState: ChatDetailUiState, onToggleMute: () -> Unit, onOpenUser: (String) -> Unit) {
    if (uiState.participantName.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f).clickable(enabled = uiState.participantId.isNotBlank()) { onOpenUser(uiState.participantId) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ConnectHubAvatar(name = uiState.participantName, imageUrl = uiState.participantAvatarUrl, size = 36.dp)
            Text(text = uiState.participantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        IconButton(onClick = onToggleMute) {
            Icon(
                imageVector = if (uiState.muted) Icons.Outlined.NotificationsOff else Icons.Outlined.Notifications,
                contentDescription = if (uiState.muted) "Unmute chat" else "Mute chat",
            )
        }
    }
}

@Composable
private fun MessageBubble(message: MessageUiModel, onRetry: (String) -> Unit) {
    val isMine = message.isMine
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = message.receipt == Receipt.Failed) { onRetry(message.clientMessageId) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = message.text,
                color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val status = when (message.receipt) {
            Receipt.Sending -> "${message.time} · Sending"
            Receipt.Sent -> "${message.time} · ✓"
            Receipt.Delivered -> "${message.time} · ✓✓"
            Receipt.Seen -> "${message.time} · Seen"
            Receipt.Failed -> "Not sent · Tap to retry"
            null -> message.time
        }
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = if (message.receipt == Receipt.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}
