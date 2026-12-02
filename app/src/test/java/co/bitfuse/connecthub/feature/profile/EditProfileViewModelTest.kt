package co.bitfuse.connecthub.feature.profile

import co.bitfuse.connecthub.core.testing.MainDispatcherRule
import co.bitfuse.connecthub.domain.model.AvatarChange
import co.bitfuse.connecthub.domain.model.ImagePurpose
import co.bitfuse.connecthub.domain.usecase.EnsureProfileUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveProfileUseCase
import co.bitfuse.connecthub.domain.usecase.UpdateProfileUseCase
import co.bitfuse.connecthub.domain.usecase.UploadImageUseCase
import co.bitfuse.connecthub.media.FakeMediaRepository
import co.bitfuse.connecthub.profile.FakeProfileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditProfileViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val media = FakeMediaRepository()

    @Test
    fun `blank name shows validation error`() = runTest {
        val viewModel = viewModel(FakeProfileRepository())
        advanceUntilIdle()

        viewModel.onNameChange("")
        viewModel.saveProfile()

        assertEquals("Name is required", viewModel.uiState.value.nameError)
    }

    @Test
    fun `saving without touching the avatar keeps it`() = runTest {
        val repository = FakeProfileRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.onNameChange("Alex Updated")
        viewModel.onBioChange("Still building Android apps.")
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals("Alex Updated", repository.updatedName)
        assertEquals("Still building Android apps.", repository.updatedBio)
        assertEquals(AvatarChange.Keep, repository.updatedAvatar)
        assertTrue(viewModel.effects.first() is EditProfileEffect.NavigateBack)
    }

    @Test
    fun `a new photo uploads as an avatar and Save sets it`() = runTest {
        val repository = FakeProfileRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.onAvatarPicked("content://camera/1")
        advanceUntilIdle()
        assertEquals(listOf("content://camera/1" to ImagePurpose.Avatar), media.uploads)
        assertEquals("content://camera/1", viewModel.uiState.value.avatarPreview) // the local photo, at once
        assertFalse(viewModel.uiState.value.canSave)

        media.finish(mediaId = "avatar-1")
        advanceUntilIdle()
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(AvatarChange.NewPhoto("avatar-1"), repository.updatedAvatar)
    }

    @Test
    fun `remove photo removes the avatar`() = runTest {
        val repository = FakeProfileRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.removeAvatar()
        assertNull(viewModel.uiState.value.avatarPreview)
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(AvatarChange.Remove, repository.updatedAvatar)
    }

    private fun viewModel(repository: FakeProfileRepository): EditProfileViewModel {
        return EditProfileViewModel(
            ensureProfileUseCase = EnsureProfileUseCase(repository),
            observeProfileUseCase = ObserveProfileUseCase(repository),
            updateProfileUseCase = UpdateProfileUseCase(repository),
            uploadImageUseCase = UploadImageUseCase(media),
        )
    }
}
