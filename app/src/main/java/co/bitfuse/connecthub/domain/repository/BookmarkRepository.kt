package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.Post
import kotlinx.coroutines.flow.Flow

interface BookmarkRepository {
    fun observeBookmarks(): Flow<List<Post>>

    /** Step 8A: bookmarks live on the server (GET /me/bookmarks), so they follow you to a new phone. */
    suspend fun refreshBookmarks()

    suspend fun removeBookmark(postId: String)
}
