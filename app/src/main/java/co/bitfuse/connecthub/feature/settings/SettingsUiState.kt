package co.bitfuse.connecthub.feature.settings

import co.bitfuse.connecthub.domain.model.PushPreferences

data class SettingsUiState(
    val isLoading: Boolean = true,
    val darkMode: Boolean = false,
    val dynamicColor: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val language: String = "English",
    /** Step 8B: which pushes this ACCOUNT gets (stored on the server). */
    val push: PushPreferences = PushPreferences(),
    val isClearingCache: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface SettingsEffect {
    data class ShowSnackbar(val message: String) : SettingsEffect
}
