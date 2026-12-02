package co.bitfuse.connecthub.data.feed

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import co.bitfuse.connecthub.core.database.ConnectHubDatabase
import co.bitfuse.connecthub.data.comment.CommentEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Room v5 (step 8A): feeds keep the server's order; refreshing a post never cascades. */
@RunWith(AndroidJUnit4::class)
class PostDaoTest {
    private lateinit var database: ConnectHubDatabase
    private lateinit var postDao: PostDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ConnectHubDatabase::class.java).allowMainThreadQueries().build()
        postDao = database.postDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun feedKeepsServerOrderNotCreatedAt() = runTest {
        // The server's order (an older post first, e.g. pinned or re-sorted) wins over createdAt.
        postDao.replaceFeed("everyone", listOf(post("old", createdAt = 1), post("new", createdAt = 2)))
        assertEquals(listOf("old", "new"), postDao.observeFeed("everyone").first().map { it.id })

        postDao.appendToFeed("everyone", listOf(post("older", createdAt = 0)))
        assertEquals(listOf("old", "new", "older"), postDao.observeFeed("everyone").first().map { it.id })

        postDao.prependToFeed("everyone", "older") // already in the feed: keeps its place
        assertEquals(listOf("old", "new", "older"), postDao.observeFeed("everyone").first().map { it.id })
    }

    @Test
    fun refreshReplacesOnlyItsOwnFeed() = runTest {
        postDao.replaceFeed("everyone", listOf(post("a"), post("b")))
        postDao.replaceFeed("following", listOf(post("b")))
        postDao.replaceFeed("everyone", listOf(post("c")))

        assertEquals(listOf("c"), postDao.observeFeed("everyone").first().map { it.id })
        assertEquals(listOf("b"), postDao.observeFeed("following").first().map { it.id })
    }

    @Test
    fun upsertingAPostKeepsItsFeedsAndComments() = runTest {
        // The @Upsert guard: INSERT OR REPLACE would DELETE the row first, and
        // ON DELETE CASCADE would silently empty its feeds and comments.
        postDao.replaceFeed("everyone", listOf(post("p1")))
        database.commentDao().upsertComment(comment("c1", postId = "p1"))

        postDao.upsertPost(post("p1").copy(likeCount = 99))

        assertEquals(listOf("p1"), postDao.observeFeed("everyone").first().map { it.id })
        assertNotNull(database.commentDao().getComment("c1"))
        assertEquals(99, postDao.getPostById("p1")?.likeCount)
    }

    @Test
    fun bookmarksKeepTheServerOrder() = runTest {
        postDao.replaceBookmarks(listOf(post("newest-saved"), post("older-saved")), nowMillis = 10_000L)
        assertEquals(listOf("newest-saved", "older-saved"), postDao.observeBookmarkedPosts().first().map { it.id })

        postDao.setBookmarkState(postId = "newest-saved", isBookmarked = false)
        assertEquals(listOf("older-saved"), postDao.observeBookmarkedPosts().first().map { it.id })
    }

    @Test
    fun deletingAPostRemovesItEverywhere() = runTest {
        postDao.replaceFeed("everyone", listOf(post("p1")))
        postDao.replaceBookmarks(listOf(post("p1")))

        postDao.deletePost("p1")

        assertEquals(emptyList<PostEntity>(), postDao.observeFeed("everyone").first())
        assertEquals(emptyList<PostEntity>(), postDao.observeBookmarkedPosts().first())
    }

    @Test
    fun postsByAuthorNewestFirst() = runTest {
        postDao.upsertPosts(listOf(post("a1", authorId = "alex", createdAt = 1), post("a2", authorId = "alex", createdAt = 2), post("m1", authorId = "maya")))
        assertEquals(listOf("a2", "a1"), postDao.observePostsByAuthor("alex").first().map { it.id })
    }

    private fun post(id: String, createdAt: Long = 1_000L, authorId: String = "user-1") = PostEntity(
        id = id,
        authorId = authorId,
        authorName = "Maya Chen",
        authorHandle = "maya_chen",
        authorAvatarUrl = null,
        content = "Cached post $id",
        imageUrl = null,
        createdAt = createdAt,
        likeCount = 0,
        commentCount = 0,
        isLiked = false,
        isBookmarked = false,
        isMine = false,
    )

    private fun comment(id: String, postId: String) = CommentEntity(
        id = id,
        postId = postId,
        authorId = "user-2",
        authorName = "Omar",
        authorHandle = "omar",
        authorAvatarUrl = null,
        text = "Nice",
        createdAt = 1L,
        isMine = false,
        canDelete = false,
    )
}
