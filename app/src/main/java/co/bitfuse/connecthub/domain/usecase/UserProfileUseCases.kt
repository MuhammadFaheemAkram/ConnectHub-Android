package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.model.User
import co.bitfuse.connecthub.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Step 8A: other people's profiles (the new user profile screen). */
class ObserveUserUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    operator fun invoke(userId: String): Flow<User?> = profileRepository.observeUser(userId)
}

class ObserveUserPostsUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    operator fun invoke(userId: String): Flow<List<Post>> = profileRepository.observePostsBy(userId)
}

class RefreshUserUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(userId: String) = profileRepository.refreshUser(userId)
}

class ToggleFollowUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(userId: String) = profileRepository.toggleFollow(userId)
}
