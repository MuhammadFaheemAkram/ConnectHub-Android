package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.AvatarChange
import co.bitfuse.connecthub.domain.repository.ProfileRepository
import javax.inject.Inject

class UpdateProfileUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(name: String, bio: String, avatar: AvatarChange) {
        profileRepository.updateProfile(name = name, bio = bio, avatar = avatar)
    }
}
