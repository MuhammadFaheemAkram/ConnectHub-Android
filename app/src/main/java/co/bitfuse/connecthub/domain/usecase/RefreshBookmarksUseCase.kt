package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.repository.BookmarkRepository
import javax.inject.Inject

class RefreshBookmarksUseCase @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
) {
    suspend operator fun invoke() = bookmarkRepository.refreshBookmarks()
}
