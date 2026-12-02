package co.bitfuse.connecthub.data.mapper

import co.bitfuse.connecthub.core.network.dto.MeDto
import co.bitfuse.connecthub.core.network.dto.ProfileDto
import co.bitfuse.connecthub.core.network.dto.UserSummaryDto
import co.bitfuse.connecthub.data.profile.ProfileEntity
import co.bitfuse.connecthub.domain.model.User

fun ProfileEntity.toDomain(): User = User(
    id = id,
    name = name,
    avatarUrl = avatarUrl.orEmpty(),
    bio = bio,
    followersCount = followersCount,
    followingCount = followingCount,
    handle = handle,
    postsCount = postsCount,
    isMe = isMe,
    isFollowing = isFollowing,
    followsYou = followsYou,
)

/** GET /me: always me, and nobody "follows" themselves. */
fun MeDto.toEntity(): ProfileEntity = ProfileEntity(
    id = id,
    name = name,
    handle = handle,
    avatarUrl = avatarUrl,
    bio = bio,
    followersCount = followersCount,
    followingCount = followingCount,
    postsCount = postsCount,
    isMe = true,
    isFollowing = false,
    followsYou = false,
)

fun MeDto.toDomain(): User = toEntity().toDomain()

fun ProfileDto.toEntity(): ProfileEntity = ProfileEntity(
    id = id,
    name = name,
    handle = handle,
    avatarUrl = avatarUrl,
    bio = bio,
    followersCount = followersCount,
    followingCount = followingCount,
    postsCount = postsCount,
    isMe = isMe,
    isFollowing = isFollowing,
    followsYou = followsYou,
)

/** A search result row: no counts in the list (they come with the full profile). */
fun UserSummaryDto.toDomain(): User = User(
    id = id,
    name = name,
    avatarUrl = avatarUrl.orEmpty(),
    bio = bio,
    followersCount = 0,
    followingCount = 0,
    handle = handle,
    isMe = isMe,
    isFollowing = isFollowing,
    followsYou = followsYou,
)
