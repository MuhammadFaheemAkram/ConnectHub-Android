package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.repository.FeedRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveFeedUseCase @Inject constructor(
    private val feedRepository: FeedRepository,
) {
    operator fun invoke(scope: FeedScope): Flow<List<Post>> = feedRepository.observeFeed(scope)
}
