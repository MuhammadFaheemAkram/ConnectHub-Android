package co.bitfuse.connecthub.core.network.dto

import kotlinx.serialization.Serializable

/**
 * The API's JSON for posts, comments, people and pages (step 8A). camelCase on
 * the wire (the server's CamelModel), so the Kotlin names match the JSON.
 *
 * DATES are ISO-8601 strings in UTC ("2026-12-02T09:15:30.123Z"). They're
 * parsed to epoch milliseconds in the mappers (IsoTime) and shown in the
 * device's own time zone by the UI; the server never sends local times.
 *
 * IDS are UUID strings, kept as String (Room and navigation use strings).
 */

/** Every list: {items, nextCursor}. nextCursor = null means "no more pages". */
@Serializable
data class PageDto<T>(
    val items: List<T>,
    val nextCursor: String? = null,
)

/** Who wrote a post or comment: enough for the card. The full profile is GET /users/{id}. */
@Serializable
data class AuthorDto(
    val id: String,
    val name: String,
    val handle: String,
    val avatarUrl: String? = null,
)

@Serializable
data class PostDto(
    val id: String,
    val author: AuthorDto,
    val content: String,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
    val createdAt: String,
    val likeCount: Int,
    val commentCount: Int,
    val isLiked: Boolean = false,
    val isBookmarked: Boolean = false,
    val isMine: Boolean = false,
)

/**
 * POST /posts (no image URL from the app since 8B: photos are uploaded). clientId: a UUID made BEFORE sending and kept across retries,
 * so a timeout-and-retry can never create the post twice (the server answers
 * 200 with the first one).
 */
@Serializable
data class CreatePostRequestDto(
    val content: String,
    /** Step 8B: an uploaded photo (READY, purpose POST). The URL comes back in the post. */
    val mediaId: String? = null,
    val clientId: String,
)

@Serializable
data class CommentDto(
    val id: String,
    val postId: String,
    val author: AuthorDto,
    val text: String,
    val createdAt: String,
    val isMine: Boolean = false,
    /** Your own comment, or any comment on your own post. */
    val canDelete: Boolean = false,
)

@Serializable
data class CreateCommentRequestDto(
    val text: String,
    val clientId: String,
)

/** GET /users/{id}, PUT/DELETE /users/{id}/follow: a profile as THIS viewer sees it. */
@Serializable
data class ProfileDto(
    val id: String,
    val name: String,
    val handle: String,
    val bio: String,
    val avatarUrl: String? = null,
    val followersCount: Int,
    val followingCount: Int,
    val postsCount: Int,
    val createdAt: String,
    val isMe: Boolean = false,
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val isBlocked: Boolean = false,
)

/** A person in a list (search results). */
@Serializable
data class UserSummaryDto(
    val id: String,
    val name: String,
    val handle: String,
    val bio: String,
    val avatarUrl: String? = null,
    val isMe: Boolean = false,
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
)

// ------------------------------------------------------------- notifications (step 8B)

@Serializable
data class NotificationPostDto(
    val id: String,
    val snippet: String,
    val imageUrl: String? = null,
)

@Serializable
data class NotificationCommentDto(
    val id: String,
    val snippet: String,
)

/** {kind, actors (newest first, up to 3), actorCount, post?, comment?}: data, not a sentence. */
@Serializable
data class NotificationDto(
    val id: String,
    val kind: String,
    val actors: List<AuthorDto>,
    val actorCount: Int,
    val post: NotificationPostDto? = null,
    val comment: NotificationCommentDto? = null,
    val createdAt: String,
    val updatedAt: String,
    val isRead: Boolean,
)

@Serializable
data class UnreadCountDto(val count: Int)

/** POST /notifications/read-all: up to the newest one the user has SEEN. */
@Serializable
data class ReadAllRequestDto(val upTo: String?)

@Serializable
data class ReadAllResponseDto(val marked: Int)
