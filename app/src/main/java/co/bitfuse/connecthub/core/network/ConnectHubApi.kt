package co.bitfuse.connecthub.core.network

import co.bitfuse.connecthub.core.network.dto.CommentDto
import co.bitfuse.connecthub.core.network.dto.ConversationDto
import co.bitfuse.connecthub.core.network.dto.MessageDto
import co.bitfuse.connecthub.core.network.dto.OpenConversationDto
import co.bitfuse.connecthub.core.network.dto.SendMessageDto
import co.bitfuse.connecthub.core.network.dto.SeqUpdateDto
import co.bitfuse.connecthub.core.network.dto.DeviceRegisterDto
import co.bitfuse.connecthub.core.network.dto.CreateCommentRequestDto
import co.bitfuse.connecthub.core.network.dto.CreatePostRequestDto
import co.bitfuse.connecthub.core.network.dto.MediaDto
import co.bitfuse.connecthub.core.network.dto.NotificationDto
import co.bitfuse.connecthub.core.network.dto.ReadAllRequestDto
import co.bitfuse.connecthub.core.network.dto.ReadAllResponseDto
import co.bitfuse.connecthub.core.network.dto.SettingsDto
import co.bitfuse.connecthub.core.network.dto.UnreadCountDto
import co.bitfuse.connecthub.core.network.dto.MeDto
import co.bitfuse.connecthub.core.network.dto.PageDto
import co.bitfuse.connecthub.core.network.dto.PostDto
import co.bitfuse.connecthub.core.network.dto.ProfileDto
import co.bitfuse.connecthub.core.network.dto.UploadRequestDto
import co.bitfuse.connecthub.core.network.dto.UploadResponseDto
import co.bitfuse.connecthub.core.network.dto.UserSummaryDto
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The ConnectHub API as Retrofit sees it (step 8A). Every call goes through
 * the @AuthenticatedClient: "Authorization: Bearer ..." is added, and a 401
 * triggers one silent refresh + retry (TokenAuthenticator).
 *
 * LISTS use CURSORS, not page numbers: pass back `nextCursor` to get the
 * next page. A page number shifts when new posts arrive (page 2 would repeat
 * posts from page 1); a cursor ("everything older than this post") doesn't.
 *
 * LIKE / BOOKMARK / FOLLOW are PUT (on) and DELETE (off): calling them twice
 * changes nothing, so a retry is always safe. Each returns the fresh object.
 */
interface ConnectHubApi {

    // ------------------------------------------------------------- me

    @GET("me")
    suspend fun getMe(): MeDto

    /**
     * Built as a JsonObject (step 8B): "send only what changed". The avatar
     * fields must be ABSENT to keep the current avatar; avatarUrl = null
     * removes it; avatarMediaId sets an uploaded photo.
     */
    @PATCH("me/profile")
    suspend fun updateProfile(@Body body: JsonObject): MeDto

    /** Step 8B: this installation's push token (FCM). */
    @PUT("me/devices/{installationId}")
    suspend fun registerDevice(@Path("installationId") installationId: String, @Body body: DeviceRegisterDto): Response<Unit>

    @GET("me/bookmarks")
    suspend fun getBookmarks(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = PAGE_SIZE,
    ): PageDto<PostDto>

    // ------------------------------------------------------------- feed & posts

    /** scope: "everyone" or "following" (people you follow + you). */
    @GET("feed")
    suspend fun getFeed(
        @Query("scope") scope: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = PAGE_SIZE,
    ): PageDto<PostDto>

    @GET("posts/{postId}")
    suspend fun getPost(@Path("postId") postId: String): PostDto

    @POST("posts")
    suspend fun createPost(@Body body: CreatePostRequestDto): PostDto

    @DELETE("posts/{postId}")
    suspend fun deletePost(@Path("postId") postId: String): Response<Unit>

    @PUT("posts/{postId}/like")
    suspend fun like(@Path("postId") postId: String): PostDto

    @DELETE("posts/{postId}/like")
    suspend fun unlike(@Path("postId") postId: String): PostDto

    @PUT("posts/{postId}/bookmark")
    suspend fun bookmark(@Path("postId") postId: String): PostDto

    @DELETE("posts/{postId}/bookmark")
    suspend fun removeBookmark(@Path("postId") postId: String): PostDto

    // ------------------------------------------------------------- comments

    /** Oldest first (a conversation reads top to bottom). */
    @GET("posts/{postId}/comments")
    suspend fun getComments(
        @Path("postId") postId: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): PageDto<CommentDto>

    @POST("posts/{postId}/comments")
    suspend fun addComment(@Path("postId") postId: String, @Body body: CreateCommentRequestDto): CommentDto

    @DELETE("comments/{commentId}")
    suspend fun deleteComment(@Path("commentId") commentId: String): Response<Unit>

    // ------------------------------------------------------------- people

    @GET("users/{userId}")
    suspend fun getUser(@Path("userId") userId: String): ProfileDto

    @GET("users/{userId}/posts")
    suspend fun getUserPosts(
        @Path("userId") userId: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = PAGE_SIZE,
    ): PageDto<PostDto>

    @PUT("users/{userId}/follow")
    suspend fun follow(@Path("userId") userId: String): ProfileDto

    @DELETE("users/{userId}/follow")
    suspend fun unfollow(@Path("userId") userId: String): ProfileDto

    // ------------------------------------------------------------- media (step 8B)

    @POST("media/uploads")
    suspend fun createUpload(@Body body: UploadRequestDto): UploadResponseDto

    @POST("media/{mediaId}/complete")
    suspend fun completeUpload(@Path("mediaId") mediaId: String): MediaDto

    @GET("media/{mediaId}")
    suspend fun getMedia(@Path("mediaId") mediaId: String): MediaDto

    // ------------------------------------------------------------- notifications & settings (step 8B)

    /** Newest group first; a group moves to the top when someone joins it. */
    @GET("notifications")
    suspend fun getNotifications(@Query("cursor") cursor: String? = null, @Query("limit") limit: Int = 50): PageDto<NotificationDto>

    @GET("notifications/unread-count")
    suspend fun getUnreadNotificationCount(): UnreadCountDto

    @POST("notifications/{notificationId}/read")
    suspend fun markNotificationRead(@Path("notificationId") notificationId: String): Response<Unit>

    @POST("notifications/read-all")
    suspend fun markAllNotificationsRead(@Body body: ReadAllRequestDto): ReadAllResponseDto

    @GET("settings")
    suspend fun getSettings(): SettingsDto

    /** One field at a time: {"pushLikes": false}. */
    @PATCH("settings")
    suspend fun updateSettings(@Body body: JsonObject): SettingsDto

    // ------------------------------------------------------------- chat (step 8B)
    // Live sending and receiving happen on the SOCKET (core/chat); REST is for
    // the list, history, catch-up, and sending while the socket reconnects.

    @GET("conversations")
    suspend fun getConversations(@Query("cursor") cursor: String? = null, @Query("limit") limit: Int = 50): PageDto<ConversationDto>

    /** Find or create THE chat with this person (the "Message" button). */
    @POST("conversations")
    suspend fun openConversation(@Body body: OpenConversationDto): ConversationDto

    @GET("conversations/unread-count")
    suspend fun getUnreadChats(): UnreadCountDto

    /** afterSeq: catch-up (oldest first); beforeSeq: older messages; neither: the newest page. */
    @GET("conversations/{conversationId}/messages")
    suspend fun getMessages(
        @Path("conversationId") conversationId: String,
        @Query("afterSeq") afterSeq: Long? = null,
        @Query("beforeSeq") beforeSeq: Long? = null,
        @Query("limit") limit: Int = 50,
    ): List<MessageDto>

    @POST("conversations/{conversationId}/messages")
    suspend fun sendMessage(@Path("conversationId") conversationId: String, @Body body: SendMessageDto): MessageDto

    @POST("conversations/{conversationId}/read")
    suspend fun markConversationRead(@Path("conversationId") conversationId: String, @Body body: SeqUpdateDto): Response<Unit>

    @PUT("conversations/{conversationId}/mute")
    suspend fun muteConversation(@Path("conversationId") conversationId: String): Response<Unit>

    @DELETE("conversations/{conversationId}/mute")
    suspend fun unmuteConversation(@Path("conversationId") conversationId: String): Response<Unit>

    // ------------------------------------------------------------- search

    /** Typo-tolerant ("nadya" finds Nadia), best matches first. */
    @GET("search/people")
    suspend fun searchPeople(@Query("q") query: String, @Query("limit") limit: Int = 10): List<UserSummaryDto>

    @GET("search/posts")
    suspend fun searchPosts(
        @Query("q") query: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = PAGE_SIZE,
    ): PageDto<PostDto>

    companion object {
        const val PAGE_SIZE = 20
    }
}
