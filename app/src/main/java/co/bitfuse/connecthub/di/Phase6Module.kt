package co.bitfuse.connecthub.di

import co.bitfuse.connecthub.core.chat.ChatSocket
import co.bitfuse.connecthub.core.push.AndroidPushNotifier
import co.bitfuse.connecthub.core.push.PushNotifier
import co.bitfuse.connecthub.core.chat.SocketIoChatSocket
import co.bitfuse.connecthub.data.repository.ChatRepositoryImpl
import co.bitfuse.connecthub.data.repository.NotificationRepositoryImpl
import co.bitfuse.connecthub.data.repository.SettingsRepositoryImpl
import co.bitfuse.connecthub.domain.repository.ChatRepository
import co.bitfuse.connecthub.domain.repository.NotificationRepository
import co.bitfuse.connecthub.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class Phase6Module {

    @Binds
    @Singleton
    abstract fun bindChatRepository(implementation: ChatRepositoryImpl): ChatRepository

    /** Step 8B: the real-time connection (Socket.IO). */
    @Binds
    @Singleton
    abstract fun bindChatSocket(implementation: SocketIoChatSocket): ChatSocket

    @Binds
    @Singleton
    abstract fun bindPushNotifier(implementation: AndroidPushNotifier): PushNotifier

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(implementation: NotificationRepositoryImpl): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(implementation: SettingsRepositoryImpl): SettingsRepository
}
