package co.bitfuse.connecthub.feature.createpost

import co.bitfuse.connecthub.core.testing.MainDispatcherRule
import co.bitfuse.connecthub.domain.model.ImagePurpose
import co.bitfuse.connecthub.domain.usecase.CreatePostUseCase
import co.bitfuse.connecthub.domain.usecase.UploadImageUseCase
import co.bitfuse.connecthub.media.FakeMediaRepository
import co.bitfuse.connecthub.post.FakePostRepository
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
class CreatePostViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val posts = FakePostRepository()
    private val media = FakeMediaRepository()
    private fun viewModel() = CreatePostViewModel(CreatePostUseCase(posts), UploadImageUseCase(media))

    @Test
    fun `submit with blank content exposes validation error`() = runTest {
        val viewModel = viewModel()

        viewModel.submit()

        assertEquals("Post text is required", viewModel.uiState.value.contentError)
    }

    @Test
    fun `text only post`() = runTest {
        val viewModel = viewModel()
        viewModel.onContentChange("A new post")

        viewModel.submit()
        advanceUntilIdle()

        assertEquals("A new post", posts.createdContent)
        assertNull(posts.createdMediaId)
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertTrue(viewModel.effects.first() is CreatePostEffect.NavigateBack)
    }

    @Test
    fun `a picked photo uploads at once, Post waits for it, then sends its media id`() = runTest {
        val viewModel = viewModel()
        viewModel.onContentChange("Look at this")

        viewModel.onPhotoPicked("content://photo/7")
        advanceUntilIdle()

        assertEquals(listOf("content://photo/7" to ImagePurpose.Post), media.uploads)
        assertTrue(viewModel.uiState.value.photo is PhotoUploadState.Uploading)
        assertFalse(viewModel.uiState.value.canSubmit) // still uploading

        media.finish(mediaId = "media-7")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canSubmit)

        viewModel.submit()
        advanceUntilIdle()
        assertEquals("media-7", posts.createdMediaId)
    }

    @Test
    fun `a failed upload can be retried or removed`() = runTest {
        val viewModel = viewModel()
        viewModel.onContentChange("Look at this")
        viewModel.onPhotoPicked("content://photo/7")
        advanceUntilIdle()

        media.fail("The photo is too large.")
        advanceUntilIdle()
        val failed = viewModel.uiState.value.photo as PhotoUploadState.Failed
        assertEquals("The photo is too large.", failed.message)
        assertFalse(viewModel.uiState.value.canSubmit)

        viewModel.retryPhoto()
        advanceUntilIdle()
        assertEquals(2, media.uploads.size)

        viewModel.removePhoto()
        assertEquals(PhotoUploadState.None, viewModel.uiState.value.photo)
        assertTrue(viewModel.uiState.value.canSubmit)
    }
}
