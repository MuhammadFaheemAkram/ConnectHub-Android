package co.bitfuse.connecthub.core.push

import android.content.Context
import android.os.Build
import android.util.Log
import co.bitfuse.connecthub.BuildConfig
import co.bitfuse.connecthub.core.auth.InstallationIdProvider
import co.bitfuse.connecthub.core.auth.SessionState
import co.bitfuse.connecthub.core.auth.TokenStore
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.dto.DeviceRegisterDto
import co.bitfuse.connecthub.core.network.orThrow
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Telling the server where to push (step 8B), the production token rules
 * agreed for ConnectHub:
 *
 *  - one device row per INSTALLATION (several phones per user are fine);
 *  - registered after login, at every app start while logged in, and
 *    whenever Firebase ROTATES the token (onNewToken);
 *  - a token belongs to ONE account: logging in as someone else on this
 *    phone moves it (the server does that, by installation id);
 *  - logout removes it on the server (POST /auth/logout), so pushes stop at once.
 *
 * Without google-services.json Firebase isn't configured: register() does
 * nothing and the app works without push (CI, other machines).
 */
@Singleton
class PushRegistrar @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ConnectHubApi,
    private val tokenStore: TokenStore,
    private val installationIds: InstallationIdProvider,
    private val json: Json,
) {
    /** token: from onNewToken; null = ask Firebase for the current one. Never throws. */
    suspend fun register(token: String? = null) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        if (tokenStore.session.value !is SessionState.LoggedIn) return // registered at the next login
        try {
            val pushToken = token ?: FirebaseMessaging.getInstance().token.await()
            val body = DeviceRegisterDto(
                pushToken = pushToken,
                appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                osVersion = "Android ${Build.VERSION.RELEASE}",
                locale = localeTag(Locale.getDefault()),
                timeZone = ZoneId.systemDefault().id,
            )
            apiCall(json) { api.registerDevice(installationIds.installationId(), body).orThrow() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Offline or Play Services missing: the next app start tries again.
            Log.w("PushRegistrar", "Push token not registered: ${error.message}")
        }
    }
}

/**
 * "en-PK": language and region only, what the server writes pushes with.
 * NOT `toLanguageTag()`: with regional preferences (Android 14+: temperature
 * unit, first day of the week) it gives "en-US-u-fw-mon-mu-celsius", the
 * server's pattern refuses the "-u-" part, and the WHOLE registration fails
 * (422: no push token stored). Found by the iOS live check, where a region
 * override gave "en-US-u-rg-pkzzzz".
 */
internal fun localeTag(locale: Locale): String? {
    val language = locale.language.takeIf { it.isNotEmpty() } ?: return null
    val region = locale.country.takeIf { it.length == 2 || it.length == 3 }
    return if (region != null) "$language-$region" else language
}
