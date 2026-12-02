package co.bitfuse.connecthub

import android.app.Application
import co.bitfuse.connecthub.core.app.AppForegroundState
import co.bitfuse.connecthub.core.chat.ChatConnection
import co.bitfuse.connecthub.core.push.PushChannels
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class ConnectHubApp : Application() {

    @Inject lateinit var foregroundState: AppForegroundState
    @Inject lateinit var chatConnection: ChatConnection

    override fun onCreate() {
        super.onCreate()
        // Step 8B: the push channels must exist before the first push arrives,
        // and the chat socket follows the app's foreground / background state.
        PushChannels.create(this)
        foregroundState.start()
        chatConnection.start()
    }
}
