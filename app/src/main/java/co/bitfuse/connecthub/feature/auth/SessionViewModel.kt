package co.bitfuse.connecthub.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.bitfuse.connecthub.domain.usecase.LogoutUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The app-wide session (step 8A: the SESSION GATE, as in Momentum Android).
 *
 * isLoggedIn: null while the tokens are still being read from disk, then
 * true / false. When a token refresh fails for good (refresh token expired or
 * revoked, account suspended: 401/403 on /auth/refresh) the TokenStore is
 * cleared, this turns false, and ConnectHubNavHost returns to the login screen
 * from wherever the user is.
 */
@HiltViewModel
class SessionViewModel @Inject constructor(
    observeSessionUseCase: ObserveSessionUseCase,
    private val logoutUseCase: LogoutUseCase,
) : ViewModel() {

    val isLoggedIn: StateFlow<Boolean?> = observeSessionUseCase()
        .map { session -> session != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
        }
    }
}
