package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.datastore.SettingsLocalDataSource
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.dto.SettingsDto
import co.bitfuse.connecthub.domain.model.AppLanguage
import co.bitfuse.connecthub.domain.model.AppSettings
import co.bitfuse.connecthub.domain.model.PushKind
import co.bitfuse.connecthub.domain.model.PushPreferences
import co.bitfuse.connecthub.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

/**
 * Settings (step 8B). Theme stays on the device; the account's settings go to
 * PATCH /settings, ONE field per change ({"pushLikes": false}), so two phones
 * changing different switches never overwrite each other.
 *
 * Optimistic: the switch moves at once (DataStore), the server's full answer
 * replaces it, and a failure puts the old values back.
 */
class SettingsRepositoryImpl @Inject constructor(
    private val settingsLocalDataSource: SettingsLocalDataSource,
    private val api: ConnectHubApi,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> = settingsLocalDataSource.settings

    override suspend fun refreshSettings() {
        withContext(dispatchers.io) {
            save(apiCall(json) { api.getSettings() })
        }
    }

    override suspend fun updateTheme(darkMode: Boolean) {
        withContext(dispatchers.io) { settingsLocalDataSource.updateTheme(darkMode) }
    }

    override suspend fun updateDynamicColor(enabled: Boolean) {
        withContext(dispatchers.io) { settingsLocalDataSource.updateDynamicColor(enabled) }
    }

    override suspend fun updateNotificationSetting(enabled: Boolean) =
        patch({ it.copy(notificationsEnabled = enabled) }) { put("pushEnabled", enabled) }

    override suspend fun updatePushPreference(kind: PushKind, enabled: Boolean) =
        patch({ it.copy(push = it.push.with(kind, enabled)) }) { put(kind.apiField, enabled) }

    override suspend fun updateLanguage(language: String) {
        val code = AppLanguage.fromDisplayName(language).code
        patch({ it.copy(language = language) }) { put("language", code) }
    }

    override suspend fun clearCache() {
        withContext(dispatchers.io) { settingsLocalDataSource.recordCacheCleared() }
    }

    private suspend fun patch(
        guess: (AppSettings) -> AppSettings,
        field: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
    ) {
        withContext(dispatchers.io) {
            val before = settingsLocalDataSource.settings.first()
            saveLocal(guess(before))
            try {
                val body: JsonObject = buildJsonObject(field)
                save(apiCall(json) { api.updateSettings(body) })
            } catch (error: Exception) {
                saveLocal(before)
                throw error
            }
        }
    }

    private suspend fun saveLocal(settings: AppSettings) {
        settingsLocalDataSource.saveAccountSettings(
            enabled = settings.notificationsEnabled,
            languageCode = AppLanguage.fromDisplayName(settings.language).code,
            push = settings.push,
        )
    }

    private suspend fun save(dto: SettingsDto) {
        settingsLocalDataSource.saveAccountSettings(
            enabled = dto.pushEnabled,
            languageCode = dto.language,
            push = PushPreferences(
                likes = dto.pushLikes,
                comments = dto.pushComments,
                follows = dto.pushFollows,
                mentions = dto.pushMentions,
                newPosts = dto.pushNewPosts,
                messages = dto.pushMessages,
            ),
        )
    }
}
