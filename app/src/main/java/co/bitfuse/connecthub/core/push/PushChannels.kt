package co.bitfuse.connecthub.core.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * The notification CHANNELS (step 8B), one per kind the server sends
 * (channel_id in each push). Android 8+ lets the user mute each one in the
 * system settings ("Likes" off, "Messages" on): the server's per-type
 * switches are for the account, channels are for this phone.
 * A push for a channel that doesn't exist lands in a generic "Miscellaneous"
 * one, so they are created at app start.
 */
object PushChannels {
    const val MESSAGES = "messages"

    private val channels = listOf(
        Triple(MESSAGES, "Messages", NotificationManager.IMPORTANCE_HIGH),
        Triple("likes", "Likes", NotificationManager.IMPORTANCE_DEFAULT),
        Triple("comments", "Comments", NotificationManager.IMPORTANCE_DEFAULT),
        Triple("follows", "New followers", NotificationManager.IMPORTANCE_DEFAULT),
        Triple("mentions", "Mentions", NotificationManager.IMPORTANCE_HIGH),
        Triple("new_posts", "Posts from people you follow", NotificationManager.IMPORTANCE_LOW),
    )

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(channels.map { (id, name, importance) -> NotificationChannel(id, name, importance) })
    }

    fun forKind(type: String): String = when (type) {
        "MESSAGE" -> MESSAGES
        "LIKE" -> "likes"
        "COMMENT" -> "comments"
        "FOLLOW" -> "follows"
        "MENTION" -> "mentions"
        else -> "new_posts"
    }
}
