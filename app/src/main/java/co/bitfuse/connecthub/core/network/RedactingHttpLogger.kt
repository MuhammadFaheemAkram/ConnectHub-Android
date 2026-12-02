package co.bitfuse.connecthub.core.network

import android.util.Log
import okhttp3.logging.HttpLoggingInterceptor

/**
 * Debug HTTP logging WITHOUT secrets (step 8A, from Momentum Android).
 *
 * BODY-level logging prints every request and response: great for learning,
 * but the login form contains the PASSWORD and login/refresh answers contain
 * TOKENS, and Logcat ends up in bug reports. So their values become "██".
 * (The Authorization header is hidden separately with redactHeader().)
 */
class RedactingHttpLogger : HttpLoggingInterceptor.Logger {
    override fun log(message: String) {
        Log.d("ConnectHubHttp", redact(message))
    }

    companion object {
        private val JSON_SECRET = Regex("\"(access_token|refresh_token|password)\"\\s*:\\s*\"[^\"]*\"")
        private val FORM_PASSWORD = Regex("(password=)[^&\\s]*")

        fun redact(message: String): String =
            message
                .replace(JSON_SECRET) { match -> "\"${match.groupValues[1]}\":\"██\"" }
                .replace(FORM_PASSWORD, "$1██")
    }
}
