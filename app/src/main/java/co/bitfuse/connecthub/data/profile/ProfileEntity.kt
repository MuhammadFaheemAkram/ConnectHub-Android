package co.bitfuse.connecthub.data.profile

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A cached profile (Room v5, step 8A): mine (from GET /me) and other people's
 * (GET /users/{id}, with the flags as I see them).
 */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val handle: String,
    val avatarUrl: String?,
    val bio: String,
    val followersCount: Int,
    val followingCount: Int,
    val postsCount: Int,
    val isMe: Boolean,
    val isFollowing: Boolean,
    val followsYou: Boolean,
)
