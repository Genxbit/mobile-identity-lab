package dev.mobileidentitylab.presentation.feature.mfa

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.usecase.MfaUseCase
import dev.mobileidentitylab.domain.usecase.MissingMfaChallengeException
import dev.mobileidentitylab.presentation.components.UiText
import dev.mobileidentitylab.presentation.components.toOperationError
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class MfaViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val mfa: MfaUseCase,
    private val sessions: SessionManager,
) : ViewModel() {
    private data class Setup(val accountId: String?, val secret: String, val provisioningUri: String?)
    private data class Operation(val setup: Setup? = null, val busy: Boolean = false, val error: UiText? = null)

    private val operation = MutableStateFlow(Operation())
    val uiState = combine(sessions.state, operation) { session, action ->
        val setup = action.setup?.takeIf { session.canOpenProfile && (session.accountId ?: session.userId) == it.accountId && !session.mfaEnabled }
        MfaUiState(
            signedIn = session.canOpenProfile,
            enabled = session.canOpenProfile && session.mfaEnabled,
            setupSecret = setup?.secret,
            provisioningUri = setup?.provisioningUri,
            busy = action.busy,
            error = action.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MfaUiState())

    fun enroll() {
        val session = sessions.state.value
        if (!session.canOpenProfile || session.mfaEnabled) return

        submit {
            val setup = accounts.enrollMfa()
            val secret = checkNotNull(setup.secret)
            operation.update { it.copy(setup = Setup(session.accountId ?: session.userId, secret, setup.provisioningUri)) }
        }
    }

    fun confirmEnrollment(code: String) {
        val session = sessions.state.value
        val setup = operation.value.setup ?: return
        if (!session.canOpenProfile || (session.accountId ?: session.userId) != setup.accountId || code.trim().length != 6) return

        submit {
            mfa.confirmEnrollment(code)
            operation.update { it.copy(setup = null) }
        }
    }

    fun verifyChallenge(code: String) {
        if (code.isBlank()) return
        submit { mfa.verifyChallenge(code) }
    }

    fun cancelChallenge() = submit { mfa.cancelChallenge() }

    fun clearError() = operation.update { it.copy(error = null) }

    private fun submit(request: suspend () -> Unit) {
        if (operation.value.busy) return
        operation.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                request()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                val message = if (error is MissingMfaChallengeException) {
                    UiText.Resource(R.string.mfa_challenge_missing)
                } else error.toOperationError()
                operation.update { it.copy(error = message) }
            } finally {
                operation.update { it.copy(busy = false) }
            }
        }
    }
}
