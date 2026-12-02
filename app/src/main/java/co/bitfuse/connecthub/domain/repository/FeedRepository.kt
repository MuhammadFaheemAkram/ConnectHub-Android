package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.model.Post
import kotlinx.coroutines.flow.Flow

/**
 * The home feeds (step 8A: from the API, cached in Room).
 *
 * observe -> always from the cache (instant, works offline);
 * refresh -> page 1 from the server REPLACES the cached feed;
 * loadMore -> the next page (by cursor) is appended.
 */
interface FeedRepository {
    fun observeFeed(scope: FeedScope): Flow<List<Post>>

    /** Returns true when there are more pages. */
    suspend fun refreshFeed(scope: FeedScope): Boolean

    /** Returns true when there are still more pages. */
    suspend fun loadMoreFeed(scope: FeedScope): Boolean

    /** Toggles the like (optimistic; the server's answer then corrects the numbers). */
    suspend fun likePost(postId: String)

    /** Toggles the bookmark. */
    suspend fun bookmarkPost(postId: String)
}
