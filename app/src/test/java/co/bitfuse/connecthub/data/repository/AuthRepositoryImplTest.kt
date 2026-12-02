package co.bitfuse.connecthub.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import co.bitfuse.connecthub.core.auth.AuthTokens
import co.bitfuse.connecthub.core.auth.FakeTokenStore
import co.bitfuse.connecthub.core.auth.InstallationIdProvider
import co.bitfuse.connecthub.core.auth.SessionState
import co.bitfuse.connecthub.core.database.LocalCache
import co.bitfuse.connecthub.core.datastore.SessionLocalDataSource
import co.bitfuse.connecthub.core.network.ApiException
import co.bitfuse.connecthub.core.network.AuthApi
import co.bitfuse.connecthub.core.network.TestApi
import co.bitfuse.connecthub.core.testing.TestDispatcherProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File

/**
 * The login / logout flow against a fake server, with the real DataStore
 * (on a temp file) and in-memory tokens. Step 8A.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryImplTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private val tokenStore = FakeTokenStore(null)
    private val cache = object : LocalCache {
        var clears = 0
        override suspend fun clear() {
            clears++
        }
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun TestScope.repository(): AuthRepositoryImpl {
        val authApi = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .client(OkHttpClient())
            .addConverterFactory(TestApi.json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AuthApi::class.java)
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "session.preferences_pb")
        }
        return AuthRepositoryImpl(
            authApi = authApi,
            api = TestApi.create(server),
            tokenStore = tokenStore,
            installationIds = object : InstallationIdProvider {
                override suspend fun installationId() = "install-1"
            },
            sessionLocalDataSource = SessionLocalDataSource(dataStore),
            localCache = cache,
            json = TestApi.json,
            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher(testScheduler)),
        )
    }

    private fun tokensJson(n: Int) =
        """{"access_token":"access-$n","token_type":"bearer","expires_in":3600,"refresh_token":"refresh-$n","refresh_expires_in":2592000}"""

    @Test
    fun `login sends the form and installation id, keeps the tokens and who I am`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setBody(tokensJson(1)))
        server.enqueue(MockResponse().setBody(TestApi.fixture("me")))

        val session = repository.login("demo@connecthub.app", "secret-password")

        val login = server.takeRequest()
        assertEquals("/api/v1/auth/login", login.path)
        assertEquals("install-1", login.getHeader("X-Installation-ID"))
        val form = login.body.readUtf8()
        assertTrue(form.contains("username=demo%40connecthub.app"))
        assertEquals("/api/v1/me", server.takeRequest().path)
        assertEquals(AuthTokens("access-1", "refresh-1"), tokenStore.currentTokensBlocking())
        assertEquals("b0a8e390-d891-4f5b-a768-da3c64f9c59b", session.userId)
        assertEquals("demo", session.user.handle)
        assertEquals(1, cache.clears) // the previous account's cache is gone
        assertEquals(session, repository.observeSession().first())
    }

    @Test
    fun `a suspended account gets the server's message`() = runTest {
        val repository = repository()
        server.enqueue(
            MockResponse().setResponseCode(403).setBody(
                """{"detail":"This account has been suspended for breaking the community rules.","code":"ACCOUNT_SUSPENDED","requestId":"r1"}""",
            ),
        )
        try {
            repository.login("spammer@example.com", "password")
            fail("expected ApiException")
        } catch (error: ApiException) {
            assertEquals("ACCOUNT_SUSPENDED", error.code)
            assertEquals("This account has been suspended for breaking the community rules.", error.message)
        }
        assertNull(tokenStore.currentTokensBlocking())
        assertNull(repository.observeSession().first())
    }

    @Test
    fun `if GET me fails after login, no half session is left`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setBody(tokensJson(1)))
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"detail":"Busy","code":"SERVER_BUSY"}"""))

        try {
            repository.login("demo@connecthub.app", "secret-password")
            fail("expected ApiException")
        } catch (error: ApiException) {
            assertEquals("SERVER_BUSY", error.code)
        }
        assertEquals(SessionState.LoggedOut, tokenStore.session.value)
    }

    @Test
    fun `sign up registers, then logs in`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setResponseCode(201).setBody(TestApi.fixture("me")))
        server.enqueue(MockResponse().setBody(tokensJson(1)))
        server.enqueue(MockResponse().setBody(TestApi.fixture("me")))

        repository.signUp("Demo User", "demo@connecthub.app", "secret-password")

        assertEquals("/api/v1/auth/register", server.takeRequest().path)
        assertEquals("/api/v1/auth/login", server.takeRequest().path)
        assertEquals("/api/v1/me", server.takeRequest().path)
    }

    @Test
    fun `logout revokes the refresh token and wipes everything local, even offline`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setBody(tokensJson(1)))
        server.enqueue(MockResponse().setBody(TestApi.fixture("me")))
        repository.login("demo@connecthub.app", "secret-password")
        server.takeRequest()
        server.takeRequest()
        server.shutdown() // offline from here on

        repository.logout()

        assertNull(tokenStore.currentTokensBlocking())
        assertNull(repository.observeSession().first())
        assertEquals(2, cache.clears)
    }
}
