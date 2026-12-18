package dev.mobileidentitylab.presentation.feature.recovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.usecase.CompleteAccountRecoveryUseCase
import dev.mobileidentitylab.presentation.components.toOperationError
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun canCompleteRecovery(code: String, password: String): Boolean =
    code.trim().length == 6 && password.isNotBlank() && password.codePointCount(0, password.length) in 15..128

@HiltViewModel
internal class RecoveryViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val completeRecovery: CompleteAccountRecoveryUseCase,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(RecoveryUiState())
    val uiState = mutableUiState.asStateFlow()

    fun start(email: String) {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) return
        submit(RecoveryOperation.RequestCode) {
            val demoCode = accountRepository.startAccountRecovery(normalizedEmail)
            mutableUiState.update { it.copy(requestedEmail = normalizedEmail, demoCode = demoCode) }
        }
    }

    fun complete(code: String, newPassword: String) {
        val email = uiState.value.requestedEmail ?: return
        if (!canCompleteRecovery(code, newPassword)) return
        submit(RecoveryOperation.Confirm) {
            val message = completeRecovery(email, code, newPassword)
            mutableUiState.update { it.copy(completionMessage = message, demoCode = null) }
        }
    }

    fun clearError() = mutableUiState.update { it.copy(error = null) }

    private fun submit(operation: RecoveryOperation, request: suspend () -> Unit) {
        if (uiState.value.operation != null) return
        val current = if (operation == RecoveryOperation.RequestCode) RecoveryUiState() else uiState.value
        mutableUiState.value = current.copy(operation = operation, error = null)
        viewModelScope.launch {
            try {
                request()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                mutableUiState.update { it.copy(error = error.toOperationError()) }
            } finally {
                mutableUiState.update { it.copy(operation = null) }
            }
        }
    }
}
