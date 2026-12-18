package dev.mobileidentitylab.presentation.feature.identity

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.repository.StoredCredentialsUnavailableException
import dev.mobileidentitylab.domain.session.ProactiveSessionRefresh
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.usecase.ManageLabSessionUseCase
import dev.mobileidentitylab.domain.usecase.SwitchBackendUseCase
import dev.mobileidentitylab.presentation.components.UiText
import dev.mobileidentitylab.presentation.components.defaultOperationError
import dev.mobileidentitylab.presentation.components.toOperationError
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
internal class IdentityViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionRepository: SessionRepository,
    private val developerToolsRepository: DeveloperToolsRepository,
    private val sessionManager: SessionManager,
    private val proactiveRefresh: ProactiveSessionRefresh,
    private val switchBackend: SwitchBackendUseCase,
    private val manageLabSession: ManageLabSessionUseCase,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(IdentityUiState(backendUrl = developerToolsRepository.backendUrl))
    val uiState = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            restoreStoredSession()
            sessionManager.state.collect { snapshot ->
                mutableUiState.update { it.copy(session = snapshot) }
            }
        }
        viewModelScope.launch {
            proactiveRefresh.observe(
                strategy = uiState.map { it.refreshStrategy },
                rotate = { uiState.value.rotateRefreshToken },
                onFailure = { failed(IdentityOperation.Refresh) },
            )
        }
    }

    fun configureBackendUrl(url: String) {
        submit(IdentityOperation.SaveBackend) {
            val activeUrl = switchBackend(url)
            mutableUiState.update { it.copy(backendUrl = activeUrl) }
        }
    }

    fun selectRefreshStrategy(strategy: RefreshStrategy) = mutableUiState.update { it.copy(refreshStrategy = strategy) }
    fun setRotateRefreshToken(enabled: Boolean) = mutableUiState.update { it.copy(rotateRefreshToken = enabled) }
    fun refreshSession() = submit(IdentityOperation.Refresh) { refreshSessionTokens() }

    fun logout() = submit(IdentityOperation.SignOut, sessionRepository::signOut)

    fun expireSession() = submit(IdentityOperation.Expire, manageLabSession::expire)
    fun revokeSession() = submit(IdentityOperation.Revoke, manageLabSession::revoke)
    fun resetLab() = submit(IdentityOperation.Reset, manageLabSession::reset)

    fun clearOperationError() = mutableUiState.update { it.copy(operationError = null) }

    private fun submit(operation: IdentityOperation, action: suspend () -> Unit) {
        viewModelScope.launch {
            if (uiState.value.isLoading) return@launch
            mutableUiState.update { it.copy(loadingOperation = operation, operationError = null) }
            try {
                action()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                val message = if (operation == IdentityOperation.SaveBackend && error is IllegalArgumentException) {
                    UiText.Resource(R.string.invalid_backend_url)
                } else error.toOperationError()
                failed(operation, message)
            } finally {
                mutableUiState.update { it.copy(loadingOperation = null) }
            }
        }
    }

    private suspend fun restoreStoredSession() {
        try {
            sessionRepository.restoreSession(uiState.value.rotateRefreshToken)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: StoredCredentialsUnavailableException) {
            failed(IdentityOperation.Restore, UiText.Resource(R.string.stored_credentials_unavailable))
        } catch (error: Exception) {
            failed(IdentityOperation.Restore, error.toOperationError())
        }
    }

    private suspend fun refreshSessionTokens() = sessionRepository.refreshSession(uiState.value.rotateRefreshToken)

    private fun failed(operation: IdentityOperation, message: UiText = defaultOperationError) {
        mutableUiState.update { it.copy(operationError = message) }
        Timber.w(context.getString(R.string.identity_operation_failed_log, context.getString(operation.label)))
    }

    fun clearCredentials() = submit(IdentityOperation.ClearCredentials, sessionRepository::clearCredentials)
}
