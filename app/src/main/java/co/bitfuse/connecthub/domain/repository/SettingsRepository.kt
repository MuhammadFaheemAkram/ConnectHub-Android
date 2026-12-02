package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.AppSettings
import co.bitfuse.connecthub.domain.model.PushKind
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>

    /** Step 8B: the account's settings from the server (GET /settings). */
    suspend fun refreshSettings()

    suspend fun updateTheme(darkMode: Boolean)

    suspend fun updateDynamicColor(enabled: Boolean)

    /** All pushes on or off (the account's pushEnabled). */
    suspend fun updateNotificationSetting(enabled: Boolean)

    suspend fun updatePushPreference(kind: PushKind, enabled: Boolean)

    suspend fun updateLanguage(language: String)

    suspend fun clearCache()
}
