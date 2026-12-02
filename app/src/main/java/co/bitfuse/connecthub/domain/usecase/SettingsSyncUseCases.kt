package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.PushKind
import co.bitfuse.connecthub.domain.repository.SettingsRepository
import javax.inject.Inject

/** Step 8B: the account's settings live on the server. */
class RefreshSettingsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    suspend operator fun invoke() = settingsRepository.refreshSettings()
}

class UpdatePushPreferenceUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    suspend operator fun invoke(kind: PushKind, enabled: Boolean) = settingsRepository.updatePushPreference(kind, enabled)
}
