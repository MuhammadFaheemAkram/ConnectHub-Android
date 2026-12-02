package co.bitfuse.connecthub.data.comment

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import co.bitfuse.connecthub.core.database.ConnectHubDatabase
import co.bitfuse.connecthub.data.feed.PostEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CommentDaoTest {
    private lateinit var database: ConnectHubDatabase
    private lateinit var commentDao: CommentDao

    @Before
    fun setUp() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ConnectHubDatabase::class.java).allowMainThreadQueries().build()
        commentDao = database.commentDao()
        database.postDao().upsertPost(
            PostEntity(
                id = "post-1", authorId = "user-1", authorName = "Maya", authorHandle = "maya", authorAvatarUrl = null,
                content = "Post", imageUrl = null, createdAt = 1L, likeCount = 0, commentCount = 2,
                isLiked = false, isBookmarked = false, isMine = false,
            ),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun commentsOldestFirst() = runTest {
        commentDao.upsertComments(listOf(comment("second", createdAt = 2), comment("first", createdAt = 1)))
        assertEquals(listOf("first", "second"), commentDao.observeComments("post-1").first().map { it.id })
    }

    @Test
    fun theServersListReplacesTheCache() = runTest {
        commentDao.upsertComments(listOf(comment("deleted-elsewhere"), comment("kept")))
        commentDao.replaceComments("post-1", listOf(comment("kept"), comment("new")))
        assertEquals(setOf("kept", "new"), commentDao.observeComments("post-1").first().map { it.id }.toSet())
    }

    private fun comment(id: String, createdAt: Long = 1L) = CommentEntity(
        id = id, postId = "post-1", authorId = "user-2", authorName = "Omar", authorHandle = "omar",
        authorAvatarUrl = null, text = "Comment $id", createdAt = createdAt, isMine = false, canDelete = false,
    )
}
