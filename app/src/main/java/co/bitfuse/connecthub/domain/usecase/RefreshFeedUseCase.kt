package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.repository.FeedRepository
import javax.inject.Inject

/** Page 1 from the server (step 8A). Returns true when more pages exist. */
class RefreshFeedUseCase @Inject constructor(
    private val feedRepository: FeedRepository,
) {
    suspend operator fun invoke(scope: FeedScope): Boolean = feedRepository.refreshFeed(scope)
}
