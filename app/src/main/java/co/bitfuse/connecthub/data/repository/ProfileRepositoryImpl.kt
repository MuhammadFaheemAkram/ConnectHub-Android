package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.datastore.SessionLocalDataSource
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.data.profile.ProfileDao
import co.bitfuse.connecthub.domain.model.AvatarChange
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.model.User
import co.bitfuse.connecthub.domain.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

/**
 * Profiles from the API (step 8A), cached in Room. "Me" is whoever
 * SessionLocalDataSource says is logged in (no more hard-coded "user-alex").
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val profileDao: ProfileDao,
    private val postDao: PostDao,
    private val session: SessionLocalDataSource,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : ProfileRepository {

    private val myId: Flow<String> = session.currentUser.filterNotNull().map { it.id }

    override fun observeProfile(): Flow<User> =
        session.currentUser.filterNotNull().flatMapLatest { me ->
            // The cached profile once GET /me has run; the session's copy until then.
            profileDao.observeProfile(me.id).map { cached -> cached?.toDomain() ?: me }
        }

    override fun observeUserPosts(): Flow<List<Post>> =
        myId.flatMapLatest { id -> observePostsBy(id) }

    override suspend fun ensureProfile() {
        withContext(dispatchers.io) {
            val me = apiCall(json) { api.getMe() }
            profileDao.upsertProfile(me.toEntity())
            session.saveUser(me.toDomain())
            val posts = apiCall(json) { api.getUserPosts(me.id) }
            postDao.upsertPosts(posts.items.map { it.toEntity() })
        }
    }

    override suspend fun updateProfile(name: String, bio: String, avatar: AvatarChange) {
        withContext(dispatchers.io) {
            // "Send only what changed": no avatar key at all keeps the current one.
            val body = buildJsonObject {
                put("name", name.trim())
                put("bio", bio.trim())
                when (avatar) {
                    AvatarChange.Keep -> Unit
                    AvatarChange.Remove -> put("avatarUrl", JsonNull)
                    is AvatarChange.NewPhoto -> put("avatarMediaId", avatar.mediaId)
                }
            }
            val me = apiCall(json) { api.updateProfile(body) }
            profileDao.upsertProfile(me.toEntity())
            session.saveUser(me.toDomain())
            // My cached posts still show the old name and avatar: fetch them again.
            val posts = apiCall(json) { api.getUserPosts(me.id) }
            postDao.upsertPosts(posts.items.map { it.toEntity() })
        }
    }

    // ---------------------------------------------------------- other people

    override fun observeUser(userId: String): Flow<User?> =
        profileDao.observeProfile(userId).map { it?.toDomain() }

    override fun observePostsBy(userId: String): Flow<List<Post>> =
        postDao.observePostsByAuthor(userId).map { posts -> posts.map { it.toDomain() } }

    override suspend fun refreshUser(userId: String) {
        withContext(dispatchers.io) {
            profileDao.upsertProfile(apiCall(json) { api.getUser(userId) }.toEntity())
            val posts = apiCall(json) { api.getUserPosts(userId) }
            postDao.upsertPosts(posts.items.map { it.toEntity() })
        }
    }

    override suspend fun toggleFollow(userId: String) {
        withContext(dispatchers.io) {
            val cached = profileDao.getProfile(userId)
                ?: apiCall(json) { api.getUser(userId) }.toEntity().also { profileDao.upsertProfile(it) }
            val following = !cached.isFollowing
            profileDao.upsertProfile(
                cached.copy(
                    isFollowing = following,
                    followersCount = (cached.followersCount + if (following) 1 else -1).coerceAtLeast(0),
                ),
            )
            try {
                // PUT = follow, DELETE = unfollow: a retry changes nothing. The answer has the true counts.
                val remote = apiCall(json) { if (following) api.follow(userId) else api.unfollow(userId) }
                profileDao.upsertProfile(remote.toEntity())
            } catch (error: Exception) {
                profileDao.upsertProfile(cached)
                throw error
            }
            refreshMyCountsQuietly() // my "following" number changed too
        }
    }

    private suspend fun refreshMyCountsQuietly() {
        try {
            val me = apiCall(json) { api.getMe() }
            profileDao.upsertProfile(me.toEntity())
            session.saveUser(me.toDomain())
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Exception) {
            // the next profile refresh corrects it
        }
    }
}
