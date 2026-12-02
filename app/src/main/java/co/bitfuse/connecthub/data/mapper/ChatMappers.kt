package co.bitfuse.connecthub.data.mapper

import co.bitfuse.connecthub.core.network.IsoTime
import co.bitfuse.connecthub.core.network.dto.ConversationDto
import co.bitfuse.connecthub.core.network.dto.MessageDto
import co.bitfuse.connecthub.data.chat.ConversationEntity
import co.bitfuse.connecthub.data.chat.MessageEntity
import co.bitfuse.connecthub.domain.model.Conversation
import co.bitfuse.connecthub.domain.model.Message
import co.bitfuse.connecthub.domain.model.MessageStatus

fun ConversationDto.toEntity(): ConversationEntity = ConversationEntity(
    id = id,
    participantId = participant.id,
    participantName = participant.name,
    participantHandle = participant.handle,
    participantAvatarUrl = participant.avatarUrl,
    lastMessageText = lastMessage?.text.orEmpty(),
    lastMessageIsMine = lastMessage?.isMine ?: false,
    lastSeq = lastMessage?.seq ?: 0,
    unreadCount = unreadCount,
    lastActivityAt = IsoTime.toEpochMillis(lastActivityAt),
    muted = muted,
    theirDeliveredSeq = theirDeliveredSeq,
    theirReadSeq = theirReadSeq,
)

fun ConversationEntity.toDomain(): Conversation = Conversation(
    id = id,
    participant = authorUser(participantId, participantName, participantHandle, participantAvatarUrl),
    lastMessage = lastMessageText,
    unreadCount = unreadCount,
    updatedAt = lastActivityAt,
    lastMessageIsMine = lastMessageIsMine,
    muted = muted,
    lastSeq = lastSeq,
    theirDeliveredSeq = theirDeliveredSeq,
    theirReadSeq = theirReadSeq,
)

/** A message the SERVER has: numbered, so SENT. */
fun MessageDto.toEntity(): MessageEntity = MessageEntity(
    id = id,
    conversationId = conversationId,
    seq = seq,
    senderId = senderId,
    clientMessageId = clientMessageId,
    text = text,
    createdAt = IsoTime.toEpochMillis(createdAt),
    isMine = isMine,
    status = MessageEntity.SENT,
)

fun MessageEntity.toDomain(): Message = Message(
    id = id,
    conversationId = conversationId,
    senderId = senderId,
    text = text,
    createdAt = createdAt,
    isMine = isMine,
    seq = seq,
    clientMessageId = clientMessageId,
    status = when (status) {
        MessageEntity.SENDING -> MessageStatus.Sending
        MessageEntity.FAILED -> MessageStatus.Failed
        else -> MessageStatus.Sent
    },
)
