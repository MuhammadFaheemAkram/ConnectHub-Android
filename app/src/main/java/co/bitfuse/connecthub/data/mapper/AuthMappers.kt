package co.bitfuse.connecthub.data.mapper

import co.bitfuse.connecthub.data.auth.UserDto
import co.bitfuse.connecthub.domain.model.User

/**
 * The fake chat service's users (step 8A keeps chat on fakes; 8B moves it to
 * the API and Socket.IO, and this mapper goes away with it).
 */
fun UserDto.toDomain(): User = User(
    id = id,
    name = name,
    avatarUrl = avatarUrl,
    bio = bio,
    followersCount = followersCount,
    followingCount = followingCount,
)
