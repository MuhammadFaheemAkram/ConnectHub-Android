package co.bitfuse.connecthub.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import co.bitfuse.connecthub.domain.model.AppLanguage
import co.bitfuse.connecthub.domain.model.AppSettings
import co.bitfuse.connecthub.domain.model.PushKind
import co.bitfuse.connecthub.domain.model.PushPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Settings on the phone (DataStore). Step 8B: the device's own settings (theme)
 * AND a cached copy of the account's settings from the server, so the screen
 * shows them instantly and offline; SettingsRepositoryImpl keeps it in step.
 */
@Singleton
class SettingsLocalDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<AppSettings> = dataStore.data.map { preferences ->
        AppSettings(
            darkMode = preferences[Keys.darkMode] ?: false,
            dynamicColor = preferences[Keys.dynamicColor] ?: false,
            notificationsEnabled = preferences[Keys.notificationsEnabled] ?: true,
            language = AppLanguage.fromCode(preferences[Keys.languageCode] ?: "en").displayName,
            push = PushPreferences(
                likes = preferences[Keys.push(PushKind.Likes)] ?: true,
                comments = preferences[Keys.push(PushKind.Comments)] ?: true,
                follows = preferences[Keys.push(PushKind.Follows)] ?: true,
                mentions = preferences[Keys.push(PushKind.Mentions)] ?: true,
                newPosts = preferences[Keys.push(PushKind.NewPosts)] ?: true,
                messages = preferences[Keys.push(PushKind.Messages)] ?: true,
            ),
        )
    }

    suspend fun updateTheme(darkMode: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.darkMode] = darkMode }
    }

    suspend fun updateDynamicColor(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.dynamicColor] = enabled }
    }

    /** The server's answer (or an optimistic guess) for the account's settings. */
    suspend fun saveAccountSettings(enabled: Boolean, languageCode: String, push: PushPreferences) {
        dataStore.edit { preferences ->
            preferences[Keys.notificationsEnabled] = enabled
            preferences[Keys.languageCode] = languageCode
            for (kind in PushKind.entries) {
                preferences[Keys.push(kind)] = push.isOn(kind)
            }
        }
    }

    suspend fun recordCacheCleared() {
        dataStore.edit { preferences -> preferences[Keys.lastCacheClearedAt] = System.currentTimeMillis() }
    }

    private object Keys {
        val darkMode = booleanPreferencesKey("dark_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val notificationsEnabled = booleanPreferencesKey("notifications_enabled")
        val languageCode = stringPreferencesKey("language_code")
        val lastCacheClearedAt = longPreferencesKey("last_cache_cleared_at")

        fun push(kind: PushKind) = booleanPreferencesKey("push_${kind.apiField}")
    }
}
