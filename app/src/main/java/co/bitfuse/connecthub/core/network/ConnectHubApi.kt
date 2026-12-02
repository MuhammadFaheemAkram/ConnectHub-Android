package co.bitfuse.connecthub.core.network

import co.bitfuse.connecthub.core.network.dto.CommentDto
import co.bitfuse.connecthub.core.network.dto.CreateCommentRequestDto
import co.bitfuse.connecthub.core.network.dto.CreatePostRequestDto
import co.bitfuse.connecthub.core.network.dto.MeDto
import co.bitfuse.connecthub.core.network.dto.PageDto
import co.bitfuse.connecthub.core.network.dto.PostDto
import co.bitfuse.connecthub.core.network.dto.ProfileDto
import co.bitfuse.connecthub.core.network.dto.ProfileUpdateDto
import co.bitfuse.connecthub.core.network.dto.UserSummaryDto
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

    @PATCH("me/profile")
    suspend fun updateProfile(@Body body: ProfileUpdateDto): MeDto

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
