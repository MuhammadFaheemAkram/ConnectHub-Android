package co.bitfuse.connecthub.profile

import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.model.User
import co.bitfuse.connecthub.domain.repository.ProfileRepository
import co.bitfuse.connecthub.feed.FeedTestData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeProfileRepository(
    initialUser: User = sampleUser(),
    initialPosts: List<Post> = emptyList(),
) : ProfileRepository {
    private val profile = MutableStateFlow(initialUser)
    private val posts = MutableStateFlow(initialPosts)
    var ensuredProfile = false
    var updatedName: String? = null
    var updatedBio: String? = null
    var updatedAvatarUrl: String? = null

    val others = MutableStateFlow<Map<String, User>>(emptyMap())
    var refreshedUserId: String? = null
    var toggledUserId: String? = null

    override fun observeProfile(): Flow<User> = profile

    override fun observeUserPosts(): Flow<List<Post>> = posts

    override suspend fun ensureProfile() {
        ensuredProfile = true
    }

    override suspend fun updateProfile(name: String, bio: String, avatarUrl: String) {
        updatedName = name
        updatedBio = bio
        updatedAvatarUrl = avatarUrl
        profile.value = profile.value.copy(
            name = name,
            bio = bio,
            avatarUrl = avatarUrl,
        )
    }

    override fun observeUser(userId: String): Flow<User?> = others.map { it[userId] }

    override fun observePostsBy(userId: String): Flow<List<Post>> = posts.map { all -> all.filter { it.author.id == userId } }

    override suspend fun refreshUser(userId: String) {
        refreshedUserId = userId
    }

    override suspend fun toggleFollow(userId: String) {
        toggledUserId = userId
        val user = others.value[userId] ?: return
        val following = !user.isFollowing
        others.value = others.value + (
            userId to user.copy(
                isFollowing = following,
                followersCount = user.followersCount + if (following) 1 else -1,
            )
        )
    }

    companion object {
        fun sampleUser(): User = FeedTestData.user(id = "user-alex").copy(
            name = "Alex Morgan",
            avatarUrl = "https://example.com/alex.png",
            bio = "Mobile Lead",
            followersCount = 1240,
            followingCount = 318,
        )
    }
}
