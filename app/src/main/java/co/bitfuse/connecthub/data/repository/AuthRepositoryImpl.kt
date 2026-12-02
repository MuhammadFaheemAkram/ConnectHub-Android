package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.auth.AuthTokens
import co.bitfuse.connecthub.core.auth.InstallationIdProvider
import co.bitfuse.connecthub.core.auth.SessionState
import co.bitfuse.connecthub.core.auth.TokenStore
import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.database.LocalCache
import co.bitfuse.connecthub.core.datastore.SessionLocalDataSource
import co.bitfuse.connecthub.core.network.AuthApi
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.dto.RefreshRequestDto
import co.bitfuse.connecthub.core.network.dto.RegisterRequestDto
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.domain.model.AuthSession
import co.bitfuse.connecthub.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject

/**
 * Login, sign-up and logout against the API (step 8A).
 *
 *   login   POST /auth/login (form, + X-Installation-ID) -> tokens, encrypted on disk
 *           GET /me -> who I am, kept in DataStore (not secret)
 *   signUp  POST /auth/register -> then the same login (register returns no tokens)
 *   logout  POST /auth/logout (revokes the refresh token; best effort) -> wipe everything local
 *
 * "Logged in" = tokens AND the account are known. When a refresh fails for
 * good (expired, revoked, suspended), TokenAuthenticator clears the tokens
 * and observeSession() turns null: the app returns to the login screen.
 */
class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val api: ConnectHubApi,
    private val tokenStore: TokenStore,
    private val installationIds: InstallationIdProvider,
    private val sessionLocalDataSource: SessionLocalDataSource,
    private val localCache: LocalCache,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : AuthRepository {

    override fun observeSession(): Flow<AuthSession?> =
        combine(
            tokenStore.session.filter { it !is SessionState.Loading }, // still reading the disk: wait
            sessionLocalDataSource.currentUser,
        ) { state, user ->
            if (state is SessionState.LoggedIn && user != null) AuthSession(userId = user.id, user = user) else null
        }.distinctUntilChanged()

    override suspend fun login(email: String, password: String): AuthSession = withContext(dispatchers.io) {
        val installationId = installationIds.installationId()
        val tokens = apiCall(json) { authApi.login(email = email, password = password, installationId = installationId) }
        localCache.clear() // a fresh cache for this account: nothing of the previous one shows
        tokenStore.save(AuthTokens(accessToken = tokens.accessToken, refreshToken = tokens.refreshToken))
        val me = try {
            apiCall(json) { api.getMe() }
        } catch (error: Exception) {
            tokenStore.clear() // half logged in is worse than not logged in
            throw error
        }
        val user = me.toDomain()
        sessionLocalDataSource.saveUser(user)
        AuthSession(userId = user.id, user = user)
    }

    override suspend fun signUp(name: String, email: String, password: String): AuthSession {
        withContext(dispatchers.io) {
            apiCall(json) { authApi.register(RegisterRequestDto(name = name, email = email, password = password)) }
        }
        return login(email = email, password = password)
    }

    override suspend fun logout() {
        withContext(dispatchers.io) {
            val refreshToken = (tokenStore.session.value as? SessionState.LoggedIn)?.tokens?.refreshToken
            if (refreshToken != null) {
                // Best effort: offline, the refresh token simply expires on its own.
                try {
                    authApi.logout(RefreshRequestDto(refreshToken))
                } catch (error: CancellationException) {
                    throw error
                } catch (ignored: Exception) {
                    // no network: log out locally anyway
                }
            }
            tokenStore.clear()
            sessionLocalDataSource.clear()
            localCache.clear()
        }
    }
}
