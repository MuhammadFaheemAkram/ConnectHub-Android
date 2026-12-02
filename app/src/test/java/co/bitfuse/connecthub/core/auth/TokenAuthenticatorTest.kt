package co.bitfuse.connecthub.core.auth

import co.bitfuse.connecthub.core.network.AuthApi
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * The real AuthInterceptor + TokenAuthenticator + Retrofit AuthApi, talking to
 * a FAKE server (MockWebServer) on localhost. The fake server accepts only
 * the access token it handed out last.
 */
class TokenAuthenticatorTest {
    private lateinit var server: MockWebServer
    private lateinit var tokenStore: FakeTokenStore
    private lateinit var client: OkHttpClient

    /** Fake server state. */
    @Volatile private var validAccessToken = "access-1"
    @Volatile private var refreshCalls = 0
    @Volatile private var refreshShouldFail = false

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/v1/auth/refresh" -> refresh()
                else -> {
                    val sent = request.getHeader("Authorization")?.removePrefix("Bearer ")
                    if (sent == validAccessToken) MockResponse().setBody("[]") else MockResponse().setResponseCode(401)
                }
            }
        }
        server.start()

        tokenStore = FakeTokenStore(AuthTokens("access-1", "refresh-1"))
        val json = Json { ignoreUnknownKeys = true }
        val authApi = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AuthApi::class.java)
        client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStore))
            .authenticator(TokenAuthenticator(tokenStore, authApi))
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Synchronized
    private fun refresh(): MockResponse {
        refreshCalls++
        if (refreshShouldFail) {
            return MockResponse().setResponseCode(401).setBody("""{"detail":"Your session has ended.","code":"UNAUTHORIZED"}""")
        }
        validAccessToken = "access-${refreshCalls + 1}"
        return MockResponse().setBody(
            """{"access_token":"$validAccessToken","token_type":"bearer","expires_in":3600,
               "refresh_token":"refresh-${refreshCalls + 1}","refresh_expires_in":2592000}""",
        )
    }

    private fun get(): Int = client.newCall(Request.Builder().url(server.url("/api/v1/feed")).build())
        .execute()
        .use { it.code }

    @Test
    fun validTokenNeedsNoRefresh() {
        assertEquals(200, get())
        assertEquals(0, refreshCalls)
    }

    @Test
    fun expiredTokenIsRefreshedAndTheRequestRetried() {
        validAccessToken = "access-2" // the server no longer accepts access-1

        assertEquals(200, get()) // the caller never sees the 401
        assertEquals(1, refreshCalls)
        assertEquals(AuthTokens("access-2", "refresh-2"), tokenStore.currentTokensBlocking())
    }

    @Test
    fun rejectedRefreshEndsTheSession() {
        validAccessToken = "something-else"
        refreshShouldFail = true

        assertEquals(401, get()) // the 401 is delivered
        assertNull(tokenStore.currentTokensBlocking())
        assertEquals(SessionState.LoggedOut, tokenStore.session.value) // -> the app shows the login screen
    }

    @Test
    fun parallel401sRefreshOnlyOnce() {
        validAccessToken = "access-2" // every request with access-1 gets a 401
        val threads = 5
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)
        val results = (1..threads).map {
            pool.submit<Int> {
                start.await()
                get()
            }
        }

        start.countDown() // all at once
        val codes = results.map { it.get(10, TimeUnit.SECONDS) }
        pool.shutdown()

        assertEquals(List(threads) { 200 }, codes)
        // Without the lock, several threads would refresh with the SAME refresh
        // token, and the real server would treat the 2nd as theft.
        assertEquals(1, refreshCalls)
    }
}

/** In-memory TokenStore for JVM tests (no DataStore, no Android Keystore). */
class FakeTokenStore(initial: AuthTokens?) : TokenStore {
    private val state = MutableStateFlow<SessionState>(
        if (initial == null) SessionState.LoggedOut else SessionState.LoggedIn(initial),
    )
    override val session: StateFlow<SessionState> = state

    override fun currentTokensBlocking(): AuthTokens? = (state.value as? SessionState.LoggedIn)?.tokens

    override suspend fun save(tokens: AuthTokens) {
        state.value = SessionState.LoggedIn(tokens)
    }

    override suspend fun clear() {
        state.value = SessionState.LoggedOut
    }
}
