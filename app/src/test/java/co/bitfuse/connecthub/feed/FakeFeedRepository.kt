package co.bitfuse.connecthub.feed

import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.repository.FeedRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeFeedRepository(
    initialPosts: List<Post> = emptyList(),
) : FeedRepository {
    private val feeds = FeedScope.entries.associateWith { MutableStateFlow(initialPosts) }
    var shouldThrowOnRefresh = false
    var likedPostId: String? = null
    var bookmarkedPostId: String? = null
    val refreshedScopes = mutableListOf<FeedScope>()
    var loadMoreCalls = 0

    override fun observeFeed(scope: FeedScope): Flow<List<Post>> = feeds.getValue(scope)

    override suspend fun refreshFeed(scope: FeedScope): Boolean {
        if (shouldThrowOnRefresh) error("Refresh failed")
        refreshedScopes += scope
        feeds.getValue(scope).value = listOf(FeedTestData.post(id = "${scope.apiValue}-1"))
        return true
    }

    override suspend fun loadMoreFeed(scope: FeedScope): Boolean {
        loadMoreCalls++
        val feed = feeds.getValue(scope)
        feed.value = feed.value + FeedTestData.post(id = "${scope.apiValue}-${feed.value.size + 1}")
        return false
    }

    override suspend fun likePost(postId: String) {
        likedPostId = postId
        update(postId) { post ->
            val liked = !post.isLiked
            post.copy(isLiked = liked, likeCount = (post.likeCount + if (liked) 1 else -1).coerceAtLeast(0))
        }
    }

    override suspend fun bookmarkPost(postId: String) {
        bookmarkedPostId = postId
        update(postId) { post -> post.copy(isBookmarked = !post.isBookmarked) }
    }

    private fun update(postId: String, change: (Post) -> Post) {
        for (feed in feeds.values) {
            feed.value = feed.value.map { post -> if (post.id == postId) change(post) else post }
        }
    }
}
