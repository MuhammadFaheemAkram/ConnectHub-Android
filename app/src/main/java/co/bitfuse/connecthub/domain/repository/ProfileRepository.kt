package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.AvatarChange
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

    /** Step 8B: the avatar is kept, removed, or replaced by an uploaded photo. */
    suspend fun updateProfile(name: String, bio: String, avatar: AvatarChange)

    // ---------------------------------------------------------- other people

    fun observeUser(userId: String): Flow<User?>

    fun observePostsBy(userId: String): Flow<List<Post>>

    /** Their profile (as I see it: isFollowing, followsYou) and their latest posts. */
    suspend fun refreshUser(userId: String)

    /** Follow if I don't, unfollow if I do. The server's counts come back. */
    suspend fun toggleFollow(userId: String)
}
