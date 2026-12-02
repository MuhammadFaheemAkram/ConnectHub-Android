package co.bitfuse.connecthub.feed

import co.bitfuse.connecthub.core.network.ApiException
import co.bitfuse.connecthub.core.network.TestApi
import co.bitfuse.connecthub.core.testing.TestDispatcherProvider
import co.bitfuse.connecthub.data.repository.FeedRepositoryImpl
import co.bitfuse.connecthub.domain.model.FeedScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * FeedRepositoryImpl with the app's real Retrofit/JSON stack against a fake
 * server (MockWebServer), and an in-memory PostDao.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedRepositoryImplTest {
    private lateinit var server: MockWebServer
    private val dao = FakePostDao()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun TestScope.repository() = FeedRepositoryImpl(
        api = TestApi.create(server),
        postDao = dao,
        json = TestApi.json,
        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher(testScheduler)),
    )

    private fun enqueue(body: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    }

    @Test
    fun `refresh replaces the feed in server order and load more appends by cursor`() = runTest {
        val repository = repository()
        dao.upsertPost(FeedTestData.postEntity(id = "stale"))
        dao.insertFeedItems(listOf(co.bitfuse.connecthub.data.feed.FeedItemEntity("everyone", "stale", 0)))
        enqueue(FeedTestData.pageJson(listOf(FeedTestData.postJson("p1"), FeedTestData.postJson("p2")), nextCursor = "c2"))
        enqueue(FeedTestData.pageJson(listOf(FeedTestData.postJson("p3")), nextCursor = null))

        assertTrue(repository.refreshFeed(FeedScope.Everyone))
        assertEquals(listOf("p1", "p2"), repository.observeFeed(FeedScope.Everyone).first().map { it.id })
        assertFalse(repository.loadMoreFeed(FeedScope.Everyone))
        assertEquals(listOf("p1", "p2", "p3"), repository.observeFeed(FeedScope.Everyone).first().map { it.id })

        val first = server.takeRequest()
        val second = server.takeRequest()
        assertEquals("/api/v1/feed?scope=everyone&limit=20", first.path)
        assertEquals("/api/v1/feed?scope=everyone&cursor=c2&limit=20", second.path)
        // The ISO-8601 UTC date became epoch millis.
        assertEquals(1_796_142_336_850L, dao.getPostById("p1")!!.createdAt)
    }

    @Test
    fun `the two feeds are separate`() = runTest {
        val repository = repository()
        enqueue(FeedTestData.pageJson(listOf(FeedTestData.postJson("a")), nextCursor = null))
        enqueue(FeedTestData.pageJson(listOf(FeedTestData.postJson("b")), nextCursor = null))

        repository.refreshFeed(FeedScope.Everyone)
        repository.refreshFeed(FeedScope.Following)

        assertEquals(listOf("a"), repository.observeFeed(FeedScope.Everyone).first().map { it.id })
        assertEquals(listOf("b"), repository.observeFeed(FeedScope.Following).first().map { it.id })
        assertEquals("/api/v1/feed?scope=everyone&limit=20", server.takeRequest().path)
        assertEquals("/api/v1/feed?scope=following&limit=20", server.takeRequest().path)
    }

    @Test
    fun `like is PUT, then the server's count wins`() = runTest {
        val repository = repository()
        dao.upsertPost(FeedTestData.postEntity(id = "p1", isLiked = false, likeCount = 4))
        enqueue(FeedTestData.postJson("p1", isLiked = true, likeCount = 9)) // others liked it meanwhile

        repository.likePost("p1")

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/posts/p1/like", request.path)
        val cached = dao.getPostById("p1")!!
        assertTrue(cached.isLiked)
        assertEquals(9, cached.likeCount)
    }

    @Test
    fun `unlike is DELETE`() = runTest {
        val repository = repository()
        dao.upsertPost(FeedTestData.postEntity(id = "p1", isLiked = true, likeCount = 5))
        enqueue(FeedTestData.postJson("p1", isLiked = false, likeCount = 4))

        repository.likePost("p1")

        assertEquals("DELETE", server.takeRequest().method)
        assertFalse(dao.getPostById("p1")!!.isLiked)
    }

    @Test
    fun `a failed like is rolled back`() = runTest {
        val repository = repository()
        dao.upsertPost(FeedTestData.postEntity(id = "p1", isLiked = false, likeCount = 4))
        enqueue(TestApi.fixture("error_not_found"), code = 404)

        try {
            repository.likePost("p1")
            fail("expected an ApiException")
        } catch (error: ApiException) {
            assertEquals("NOT_FOUND", error.code)
        }

        val cached = dao.getPostById("p1")!!
        assertFalse(cached.isLiked)
        assertEquals(4, cached.likeCount)
    }

    @Test
    fun `bookmark is PUT and lands in the bookmarks list`() = runTest {
        val repository = repository()
        dao.upsertPost(FeedTestData.postEntity(id = "p1", isBookmarked = false))
        enqueue(FeedTestData.postJson("p1", isBookmarked = true))

        repository.bookmarkPost("p1")

        assertEquals("/api/v1/posts/p1/bookmark", server.takeRequest().path)
        assertTrue(dao.getPostById("p1")!!.isBookmarked)
        assertEquals(listOf("p1"), dao.bookmarkedIds())
    }

    @Test
    fun `load more without a cursor waits for a refresh`() = runTest {
        val repository = repository()
        assertFalse(repository.loadMoreFeed(FeedScope.Everyone))
        assertEquals(0, server.requestCount)
    }
}
