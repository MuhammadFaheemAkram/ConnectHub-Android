package co.bitfuse.connecthub.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import co.bitfuse.connecthub.core.database.ConnectHubDatabase
import co.bitfuse.connecthub.core.database.DatabasePlaceholder
import co.bitfuse.connecthub.data.chat.ChatDao
import co.bitfuse.connecthub.data.comment.CommentDao
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.notification.NotificationDao
import co.bitfuse.connecthub.data.profile.ProfileDao
import co.bitfuse.connecthub.data.search.RecentSearchDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideConnectHubDatabase(
        @ApplicationContext context: Context,
    ): ConnectHubDatabase {
        return Room.databaseBuilder(
            context,
            ConnectHubDatabase::class.java,
            DatabasePlaceholder.databaseName,
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build()
    }

    @Provides
    fun providePostDao(database: ConnectHubDatabase): PostDao = database.postDao()

    @Provides
    fun provideCommentDao(database: ConnectHubDatabase): CommentDao = database.commentDao()

    @Provides
    fun provideRecentSearchDao(database: ConnectHubDatabase): RecentSearchDao = database.recentSearchDao()

    @Provides
    fun provideProfileDao(database: ConnectHubDatabase): ProfileDao = database.profileDao()

    @Provides
    fun provideChatDao(database: ConnectHubDatabase): ChatDao = database.chatDao()

    @Provides
    fun provideNotificationDao(database: ConnectHubDatabase): NotificationDao = database.notificationDao()

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `comments` (
                    `id` TEXT NOT NULL,
                    `postId` TEXT NOT NULL,
                    `authorId` TEXT NOT NULL,
                    `authorName` TEXT NOT NULL,
                    `authorAvatarUrl` TEXT NOT NULL,
                    `authorBio` TEXT NOT NULL,
                    `authorFollowersCount` INTEGER NOT NULL,
                    `authorFollowingCount` INTEGER NOT NULL,
                    `text` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `isOwnComment` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`postId`) REFERENCES `posts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_comments_postId` ON `comments` (`postId`)")
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `recent_searches` (
                    `query` TEXT NOT NULL,
                    `searchedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`query`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `profiles` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `avatarUrl` TEXT NOT NULL,
                    `bio` TEXT NOT NULL,
                    `followersCount` INTEGER NOT NULL,
                    `followingCount` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO `profiles`
                (`id`, `name`, `avatarUrl`, `bio`, `followersCount`, `followingCount`)
                VALUES (
                    'user-alex',
                    'Alex Morgan',
                    'https://images.unsplash.com/photo-1517841905240-472988babdf9',
                    'Building thoughtful Android apps with Compose.',
                    1240,
                    318
                )
                """.trimIndent(),
            )
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `conversations` (
                    `id` TEXT NOT NULL,
                    `participantId` TEXT NOT NULL,
                    `participantName` TEXT NOT NULL,
                    `participantAvatarUrl` TEXT NOT NULL,
                    `participantBio` TEXT NOT NULL,
                    `participantFollowersCount` INTEGER NOT NULL,
                    `participantFollowingCount` INTEGER NOT NULL,
                    `lastMessage` TEXT NOT NULL,
                    `unreadCount` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `messages` (
                    `id` TEXT NOT NULL,
                    `conversationId` TEXT NOT NULL,
                    `senderId` TEXT NOT NULL,
                    `text` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `isMine` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_conversationId` ON `messages` (`conversationId`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `notifications` (
                    `id` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `body` TEXT NOT NULL,
                    `postId` TEXT,
                    `createdAt` INTEGER NOT NULL,
                    `isRead` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
        }
    }

    /**
     * Step 8A: from fake data to the API's. The cached posts, comments,
     * bookmarks and profiles of the fake era ("post-001", "user-alex") mean
     * nothing to the server, and their columns changed (author @handle,
     * isMine, canDelete; no page number). They're a CACHE: dropped and created
     * empty, and the next refresh fills them. Recent searches, chats and
     * notifications (still on fakes until 8B) are kept.
     * The CREATE statements are Room's own, copied from app/schemas/.../5.json.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `comments`")
            db.execSQL("DROP TABLE IF EXISTS `bookmarked_posts`")
            db.execSQL("DROP TABLE IF EXISTS `posts`")
            db.execSQL("DROP TABLE IF EXISTS `profiles`")
            for (statement in SCHEMA_5_CONTENT_TABLES) {
                db.execSQL(statement)
            }
        }
    }

    private val SCHEMA_5_CONTENT_TABLES = listOf(
        "CREATE TABLE IF NOT EXISTS `posts` (`id` TEXT NOT NULL, `authorId` TEXT NOT NULL, `authorName` TEXT NOT NULL, `authorHandle` TEXT NOT NULL, `authorAvatarUrl` TEXT, `content` TEXT NOT NULL, `imageUrl` TEXT, `createdAt` INTEGER NOT NULL, `likeCount` INTEGER NOT NULL, `commentCount` INTEGER NOT NULL, `isLiked` INTEGER NOT NULL, `isBookmarked` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_posts_authorId` ON `posts` (`authorId`)",
        "CREATE TABLE IF NOT EXISTS `feed_items` (`scope` TEXT NOT NULL, `postId` TEXT NOT NULL, `position` INTEGER NOT NULL, PRIMARY KEY(`scope`, `postId`), FOREIGN KEY(`postId`) REFERENCES `posts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_feed_items_postId` ON `feed_items` (`postId`)",
        "CREATE TABLE IF NOT EXISTS `bookmarked_posts` (`postId` TEXT NOT NULL, `bookmarkedAt` INTEGER NOT NULL, PRIMARY KEY(`postId`), FOREIGN KEY(`postId`) REFERENCES `posts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_bookmarked_posts_postId` ON `bookmarked_posts` (`postId`)",
        "CREATE TABLE IF NOT EXISTS `comments` (`id` TEXT NOT NULL, `postId` TEXT NOT NULL, `authorId` TEXT NOT NULL, `authorName` TEXT NOT NULL, `authorHandle` TEXT NOT NULL, `authorAvatarUrl` TEXT, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, `canDelete` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`postId`) REFERENCES `posts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_comments_postId` ON `comments` (`postId`)",
        "CREATE TABLE IF NOT EXISTS `profiles` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `handle` TEXT NOT NULL, `avatarUrl` TEXT, `bio` TEXT NOT NULL, `followersCount` INTEGER NOT NULL, `followingCount` INTEGER NOT NULL, `postsCount` INTEGER NOT NULL, `isMe` INTEGER NOT NULL, `isFollowing` INTEGER NOT NULL, `followsYou` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    )

    /**
     * Step 8B: chat and notifications come from the server now. Their fake-era
     * tables (fake ids, a different shape: no seq, no outbox status, a
     * pre-written sentence) are a cache: dropped and created empty; the next
     * refresh fills them. Posts, comments, profiles and recent searches stay.
     * The CREATE statements are Room's own, from app/schemas/.../6.json.
     */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `messages`")
            db.execSQL("DROP TABLE IF EXISTS `conversations`")
            db.execSQL("DROP TABLE IF EXISTS `notifications`")
            for (statement in SCHEMA_6_CHAT_TABLES) {
                db.execSQL(statement)
            }
        }
    }

    private val SCHEMA_6_CHAT_TABLES = listOf(
        "CREATE TABLE IF NOT EXISTS `conversations` (`id` TEXT NOT NULL, `participantId` TEXT NOT NULL, `participantName` TEXT NOT NULL, `participantHandle` TEXT NOT NULL, `participantAvatarUrl` TEXT, `lastMessageText` TEXT NOT NULL, `lastMessageIsMine` INTEGER NOT NULL, `lastSeq` INTEGER NOT NULL, `unreadCount` INTEGER NOT NULL, `lastActivityAt` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `theirDeliveredSeq` INTEGER NOT NULL, `theirReadSeq` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `messages` (`id` TEXT NOT NULL, `conversationId` TEXT NOT NULL, `seq` INTEGER, `senderId` TEXT NOT NULL, `clientMessageId` TEXT NOT NULL, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, `status` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_messages_conversationId_seq` ON `messages` (`conversationId`, `seq`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_messages_clientMessageId` ON `messages` (`clientMessageId`)",
        "CREATE TABLE IF NOT EXISTS `notifications` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `postId` TEXT, `actorId` TEXT, `actorAvatarUrl` TEXT, `createdAt` INTEGER NOT NULL, `updatedAtIso` TEXT NOT NULL, `isRead` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    )
}
