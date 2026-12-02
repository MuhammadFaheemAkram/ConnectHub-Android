package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.repository.FeedRepository
import javax.inject.Inject

/** The next page, by cursor (step 8A). Returns true when still more pages exist. */
class LoadMoreFeedUseCase @Inject constructor(
    private val feedRepository: FeedRepository,
) {
    suspend operator fun invoke(scope: FeedScope): Boolean = feedRepository.loadMoreFeed(scope)
}
