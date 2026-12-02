package co.bitfuse.connecthub.feature.feed

import co.bitfuse.connecthub.core.testing.MainDispatcherRule
import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.usecase.BookmarkPostUseCase
import co.bitfuse.connecthub.domain.usecase.LikePostUseCase
import co.bitfuse.connecthub.domain.usecase.LoadMoreFeedUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveFeedUseCase
import co.bitfuse.connecthub.domain.usecase.RefreshFeedUseCase
import co.bitfuse.connecthub.feed.FakeFeedRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial load refreshes the For you feed`() = runTest {
        val repository = FakeFeedRepository()
        val viewModel = viewModel(repository)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(FeedScope.Everyone, state.scope)
        assertEquals(listOf("everyone-1"), state.posts.map { it.id })
        assertTrue(state.canLoadMore)
        assertEquals(listOf(FeedScope.Everyone), repository.refreshedScopes)
    }

    @Test
    fun `switching to Following shows and refreshes that feed`() = runTest {
        val repository = FakeFeedRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.selectScope(FeedScope.Following)
        advanceUntilIdle()

        assertEquals(FeedScope.Following, viewModel.uiState.value.scope)
        assertEquals(listOf("following-1"), viewModel.uiState.value.posts.map { it.id })
        assertEquals(listOf(FeedScope.Everyone, FeedScope.Following), repository.refreshedScopes)
    }

    @Test
    fun `load more appends the next page`() = runTest {
        val repository = FakeFeedRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.loadNextPage()
        advanceUntilIdle()

        assertEquals(listOf("everyone-1", "everyone-2"), viewModel.uiState.value.posts.map { it.id })
        assertFalse(viewModel.uiState.value.canLoadMore)
        viewModel.loadNextPage() // no more pages: no call
        advanceUntilIdle()
        assertEquals(1, repository.loadMoreCalls)
    }

    @Test
    fun `initial refresh failure exposes error state`() = runTest {
        val repository = FakeFeedRepository().apply { shouldThrowOnRefresh = true }
        val viewModel = viewModel(repository)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Refresh failed", state.errorMessage)
        assertTrue(state.posts.isEmpty())
    }

    @Test
    fun `like action delegates to use case and updates feed state`() = runTest {
        val repository = FakeFeedRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.likePost("everyone-1")
        advanceUntilIdle()

        assertEquals("everyone-1", repository.likedPostId)
        assertTrue(viewModel.uiState.value.posts.first().isLiked)
    }

    @Test
    fun `bookmark action delegates to use case and updates feed state`() = runTest {
        val repository = FakeFeedRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.bookmarkPost("everyone-1")
        advanceUntilIdle()

        assertEquals("everyone-1", repository.bookmarkedPostId)
        assertTrue(viewModel.uiState.value.posts.first().isBookmarked)
    }

    @Test
    fun `the author headline is the handle`() = runTest {
        val viewModel = viewModel(FakeFeedRepository())
        advanceUntilIdle()
        assertEquals("@maya_chen", viewModel.uiState.value.posts.first().authorHeadline)
    }

    private fun viewModel(repository: FakeFeedRepository): FeedViewModel {
        return FeedViewModel(
            observeFeedUseCase = ObserveFeedUseCase(repository),
            refreshFeedUseCase = RefreshFeedUseCase(repository),
            loadMoreFeedUseCase = LoadMoreFeedUseCase(repository),
            likePostUseCase = LikePostUseCase(repository),
            bookmarkPostUseCase = BookmarkPostUseCase(repository),
        )
    }
}
