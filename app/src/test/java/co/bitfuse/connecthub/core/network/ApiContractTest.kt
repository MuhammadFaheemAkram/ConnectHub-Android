package co.bitfuse.connecthub.core.network

import co.bitfuse.connecthub.core.network.dto.CommentDto
import co.bitfuse.connecthub.core.network.dto.MeDto
import co.bitfuse.connecthub.core.network.dto.PageDto
import co.bitfuse.connecthub.core.network.dto.PostDto
import co.bitfuse.connecthub.core.network.dto.ProfileDto
import co.bitfuse.connecthub.core.network.dto.TokenResponseDto
import co.bitfuse.connecthub.core.network.dto.UserSummaryDto
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/**
 * CONTRACT TESTS (step 8A): the app's DTOs against responses RECORDED from the
 * real ConnectHub API (app/src/test/resources/contract/, tokens redacted).
 * If the server renames a field or changes a type, this fails here, not as a
 * crash on someone's phone. Re-record after a backend change.
 */
class ApiContractTest {
    private val json = TestApi.json

    @Test
    fun `login answers snake_case tokens`() {
        val tokens = json.decodeFromString<TokenResponseDto>(TestApi.fixture("login"))
        assertTrue(tokens.accessToken.isNotBlank())
        assertTrue(tokens.refreshToken.isNotBlank())
        assertEquals(3600L, tokens.expiresInSeconds)
    }

    @Test
    fun `me has the email and the counters`() {
        val me = json.decodeFromString<MeDto>(TestApi.fixture("me"))
        assertEquals("demo@connecthub.app", me.email)
        assertTrue(me.handle.isNotBlank())
        assertTrue(me.toDomain().isMe)
    }

    @Test
    fun `a feed page has posts and a cursor`() {
        val page = json.decodeFromString<PageDto<PostDto>>(TestApi.fixture("feed_page"))
        assertEquals(3, page.items.size)
        assertNotNull(page.nextCursor)
        val post = page.items.first().toEntity()
        assertTrue(post.createdAt > 1_700_000_000_000L) // parsed from ISO-8601, not 0
        assertTrue(post.authorHandle.isNotBlank())
    }

    @Test
    fun `a single post parses`() {
        val post = json.decodeFromString<PostDto>(TestApi.fixture("post"))
        assertTrue(post.content.isNotBlank())
    }

    @Test
    fun `comments carry who may delete them`() {
        val page = json.decodeFromString<PageDto<CommentDto>>(TestApi.fixture("comments_page"))
        assertTrue(page.items.isNotEmpty())
        val comment = page.items.first().toEntity()
        assertEquals(page.items.first().canDelete, comment.toDomain().canDelete)
    }

    @Test
    fun `a profile has the viewer's flags`() {
        val profile = json.decodeFromString<ProfileDto>(TestApi.fixture("profile"))
        assertEquals("maya_chen", profile.handle)
        assertFalse(profile.isMe)
        assertEquals(profile.isFollowing, profile.toEntity().toDomain().isFollowing)
    }

    @Test
    fun `people search tolerates typos`() {
        val people = json.decodeFromString<List<UserSummaryDto>>(TestApi.fixture("search_people"))
        assertEquals("nadia_khan", people.first().handle) // the query was "nadya"
    }

    @Test
    fun `errors become a readable ApiException`() {
        val notFound = httpError(404, TestApi.fixture("error_not_found")).toApiException(json)
        assertEquals("NOT_FOUND", notFound.code)
        assertNotNull(notFound.requestId)

        val invalid = httpError(422, TestApi.fixture("error_validation")).toApiException(json)
        assertEquals("VALIDATION_ERROR", invalid.code)
        assertTrue(invalid.fieldErrors.containsKey("content"))
        assertTrue(invalid.message!!.contains("content"))
    }

    @Test
    fun `a non-JSON error page still gives a message`() {
        val error = httpError(502, "<html>Bad gateway</html>").toApiException(json)
        assertEquals("HTTP_502", error.code)
    }

    private fun httpError(code: Int, body: String) =
        HttpException(Response.error<Any>(code, body.toResponseBody(null)))
}
