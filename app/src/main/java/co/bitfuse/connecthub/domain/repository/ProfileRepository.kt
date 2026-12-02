package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Profiles (step 8A): MY profile (GET /me, PATCH /me/profile) and OTHER
 * people's (GET /users/{id}, follow / unfollow). All cached in Room.
 */
interface ProfileRepository {
    /** The logged-in account. */
    fun observeProfile(): Flow<User>

    fun observeUserPosts(): Flow<List<Post>>

    /** Fetch my profile and my posts from the server (name kept from the fake era). */
    suspend fun ensureProfile()

    suspend fun updateProfile(name: String, bio: String, avatarUrl: String)

    // ---------------------------------------------------------- other people

    fun observeUser(userId: String): Flow<User?>

    fun observePostsBy(userId: String): Flow<List<Post>>

    /** Their profile (as I see it: isFollowing, followsYou) and their latest posts. */
    suspend fun refreshUser(userId: String)

    /** Follow if I don't, unfollow if I do. The server's counts come back. */
    suspend fun toggleFollow(userId: String)
}
