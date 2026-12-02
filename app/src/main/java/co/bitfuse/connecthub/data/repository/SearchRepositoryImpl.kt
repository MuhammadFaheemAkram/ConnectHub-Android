package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.data.search.RecentSearchDao
import co.bitfuse.connecthub.data.search.RecentSearchEntity
import co.bitfuse.connecthub.domain.model.SearchResults
import co.bitfuse.connecthub.domain.repository.SearchRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject

/**
 * Search on the SERVER (step 8A): people with typo tolerance ("nadya" finds
 * Nadia, pg_trgm) and posts by full-text search. The fake era searched only
 * the posts already cached on the phone, and a fixed list of four people.
 * Recent searches stay on the phone (they're nobody else's business).
 */
class SearchRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val postDao: PostDao,
    private val recentSearchDao: RecentSearchDao,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : SearchRepository {

    override fun search(query: String): Flow<SearchResults> = flow {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            emit(SearchResults())
            return@flow
        }
        val results = coroutineScope {
            // Both requests at once: the screen waits for the slower one, not the sum.
            val people = async { apiCall(json) { api.searchPeople(trimmed) } }
            val posts = async { apiCall(json) { api.searchPosts(trimmed) } }
            val postEntities = posts.await().items.map { it.toEntity() }
            postDao.upsertPosts(postEntities) // tapping a result opens it from the cache
            SearchResults(
                users = people.await().map { it.toDomain() },
                posts = postEntities.map { it.toDomain() },
            )
        }
        emit(results)
    }.flowOn(dispatchers.io)

    override fun observeRecentSearches(): Flow<List<String>> =
        recentSearchDao.observeRecentSearches().map { searches -> searches.map { it.query } }

    override suspend fun saveRecentSearch(query: String) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) return
        withContext(dispatchers.io) {
            recentSearchDao.upsertRecentSearch(RecentSearchEntity(query = trimmedQuery, searchedAt = System.currentTimeMillis()))
        }
    }

    override suspend fun clearRecentSearches() {
        withContext(dispatchers.io) {
            recentSearchDao.clearRecentSearches()
        }
    }
}
