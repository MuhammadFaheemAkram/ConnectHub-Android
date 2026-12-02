package co.bitfuse.connecthub.core.push

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import co.bitfuse.connecthub.MainActivity
import co.bitfuse.connecthub.R
import co.bitfuse.connecthub.core.app.DeepLinkBus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Notifications the APP shows itself (step 8B): a push that arrives while
 * the app is in the foreground (FCM doesn't display those), and chat messages
 * received over the socket for a chat that isn't open (the "in-app banner":
 * a heads-up notification on the messages channel).
 *
 * TAG = the server's collapse key ("chat:<conversation>", "like:<post>"): a new
 * message REPLACES the previous notification of the same chat instead of
 * stacking ten of them, like the system does for the pushes.
 */
interface PushNotifier {
    fun show(type: String, title: String, body: String, tag: String, data: Map<String, String>)

    fun cancel(tag: String)
}

@Singleton
class AndroidPushNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : PushNotifier {
    override fun show(type: String, title: String, body: String, tag: String, data: Map<String, String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return // the user said no: respect it
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(DeepLinkBus.EXTRA_TYPE, type)
            data.forEach { (key, value) -> putExtra(key, value) }
        }
        val pending = PendingIntent.getActivity(
            context,
            tag.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, PushChannels.forKind(type))
            .setSmallIcon(R.drawable.ic_stat_connecthub)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(if (type == "MESSAGE") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(tag, 0, notification)
    }

    override fun cancel(tag: String) {
        NotificationManagerCompat.from(context).cancel(tag, 0)
    }
}
