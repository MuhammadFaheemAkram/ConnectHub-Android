package co.bitfuse.connecthub.di

import co.bitfuse.connecthub.core.media.AndroidImagePreparer
import co.bitfuse.connecthub.core.media.ImagePreparer
import co.bitfuse.connecthub.data.repository.CommentRepositoryImpl
import co.bitfuse.connecthub.data.repository.MediaRepositoryImpl
import co.bitfuse.connecthub.data.repository.FeedRepositoryImpl
import co.bitfuse.connecthub.data.repository.PostRepositoryImpl
import co.bitfuse.connecthub.domain.repository.CommentRepository
import co.bitfuse.connecthub.domain.repository.FeedRepository
import co.bitfuse.connecthub.domain.repository.MediaRepository
import co.bitfuse.connecthub.domain.repository.PostRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Step 8A: the repositories now call ConnectHubApi (NetworkModule); the fake services are gone. */
@Module
@InstallIn(SingletonComponent::class)
abstract class FeedModule {
    @Binds
    @Singleton
    abstract fun bindFeedRepository(implementation: FeedRepositoryImpl): FeedRepository

    @Binds
    @Singleton
    abstract fun bindPostRepository(implementation: PostRepositoryImpl): PostRepository

    @Binds
    @Singleton
    abstract fun bindCommentRepository(implementation: CommentRepositoryImpl): CommentRepository

    /** Step 8B: photo uploads. */
    @Binds
    @Singleton
    abstract fun bindMediaRepository(implementation: MediaRepositoryImpl): MediaRepository

    @Binds
    @Singleton
    abstract fun bindImagePreparer(implementation: AndroidImagePreparer): ImagePreparer
}
