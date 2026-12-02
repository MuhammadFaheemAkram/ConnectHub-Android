package co.bitfuse.connecthub.feature.userprofile

import kotlinx.coroutines.flow.first
import co.bitfuse.connecthub.domain.usecase.OpenConversationUseCase
import androidx.lifecycle.SavedStateHandle
import co.bitfuse.connecthub.core.testing.MainDispatcherRule
import co.bitfuse.connecthub.domain.usecase.BookmarkPostUseCase
import co.bitfuse.connecthub.domain.usecase.LikePostUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveUserPostsUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveUserUseCase
import co.bitfuse.connecthub.domain.usecase.RefreshUserUseCase
import co.bitfuse.connecthub.domain.usecase.ToggleFollowUseCase
import co.bitfuse.connecthub.feed.FakeFeedRepository
import co.bitfuse.connecthub.feed.FeedTestData
import co.bitfuse.connecthub.profile.FakeProfileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UserProfileViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val chat = co.bitfuse.connecthub.chat.FakeChatRepository()

    private val maya = FeedTestData.user(id = "maya").copy(followersCount = 10, followsYou = true)

    private fun viewModel(profiles: FakeProfileRepository, feed: FakeFeedRepository = FakeFeedRepository()) =
        UserProfileViewModel(
            savedStateHandle = SavedStateHandle(mapOf("userId" to "maya")),
            observeUserUseCase = ObserveUserUseCase(profiles),
            observeUserPostsUseCase = ObserveUserPostsUseCase(profiles),
            refreshUserUseCase = RefreshUserUseCase(profiles),
            toggleFollowUseCase = ToggleFollowUseCase(profiles),
            likePostUseCase = LikePostUseCase(feed),
            bookmarkPostUseCase = BookmarkPostUseCase(feed),
            openConversationUseCase = OpenConversationUseCase(chat),
        )

    @Test
    fun `opens from the route id and refreshes that person`() = runTest {
        val profiles = FakeProfileRepository().apply { others.value = mapOf("maya" to maya) }
        val viewModel = viewModel(profiles)
        advanceUntilIdle()

        assertEquals("maya", profiles.refreshedUserId)
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Maya Chen", state.user?.name)
        assertTrue(state.user!!.followsYou)
    }

    @Test
    fun `follow updates the button and the count`() = runTest {
        val profiles = FakeProfileRepository().apply { others.value = mapOf("maya" to maya) }
        val viewModel = viewModel(profiles)
        advanceUntilIdle()

        viewModel.toggleFollow()
        advanceUntilIdle()

        assertEquals("maya", profiles.toggledUserId)
        assertTrue(viewModel.uiState.value.user!!.isFollowing)
        assertEquals(11, viewModel.uiState.value.user!!.followersCount)
        assertFalse(viewModel.uiState.value.isUpdatingFollow)
    }

    @Test
    fun `Message opens the chat with this person`() = runTest {
        val profiles = FakeProfileRepository().apply { others.value = mapOf("maya" to maya) }
        val viewModel = viewModel(profiles)
        advanceUntilIdle()

        viewModel.message()
        advanceUntilIdle()

        assertEquals("maya", chat.openedWith)
        assertEquals("conversation-with-maya", viewModel.openChat.first())
    }
}
