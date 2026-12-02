package co.bitfuse.connecthub.feature.profile

import co.bitfuse.connecthub.domain.model.AvatarChange

data class EditProfileUiState(
    val name: String = "",
    val bio: String = "",
    /** The avatar the server has now ("" = none). */
    val currentAvatarUrl: String = "",
    /** Step 8B: what Save does with the avatar. */
    val avatarChange: AvatarChange = AvatarChange.Keep,
    /** The picked photo, shown while it uploads and after. */
    val pickedPhotoUri: String? = null,
    val isUploadingAvatar: Boolean = false,
    val avatarError: String? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val nameError: String? = null,
    val bioError: String? = null,
    val generalError: String? = null,
) {
    /** What the avatar circle shows right now. */
    val avatarPreview: String?
        get() = when (avatarChange) {
            AvatarChange.Remove -> null
            is AvatarChange.NewPhoto -> pickedPhotoUri
            AvatarChange.Keep -> pickedPhotoUri ?: currentAvatarUrl.ifBlank { null }
        }

    val canSave: Boolean
        get() = name.isNotBlank() &&
            bio.length <= maxBioLength &&
            !isUploadingAvatar &&
            !isLoading &&
            !isSaving

    companion object {
        const val maxBioLength = 160
    }
}

sealed interface EditProfileEffect {
    data object NavigateBack : EditProfileEffect
    data class ShowSnackbar(val message: String) : EditProfileEffect
}
