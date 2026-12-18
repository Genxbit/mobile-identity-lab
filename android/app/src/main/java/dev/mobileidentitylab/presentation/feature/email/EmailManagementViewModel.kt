package dev.mobileidentitylab.presentation.feature.email

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.usecase.VerifyEmailUseCase
import dev.mobileidentitylab.presentation.components.UiText
import dev.mobileidentitylab.presentation.components.toOperationError
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
internal class EmailManagementViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val emailVerification: VerifyEmailUseCase,
    private val sessions: SessionManager,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val state = MutableStateFlow(EmailManagementUiState(newEmail = savedStateHandle[NewEmailKey] ?: ""))
    val uiState = state.asStateFlow()

    init {
        viewModelScope.launch {
            sessions.state.collect { session ->
                if (!session.canOpenProfile && state.value.signedIn) {
                    savedStateHandle.remove<String>(NewEmailKey)
                    state.value = EmailManagementUiState()
                } else {
                    state.update { it.copy(signedIn = session.canOpenProfile) }
                }
            }
        }
    }

    fun editEmail(email: String) {
        if (state.value.busy) return
        savedStateHandle[NewEmailKey] = email
        state.update { it.copy(newEmail = email) }
    }

    fun requestVerification() = submit(EmailOperation.RequestVerification) {
        val demoCode = emailVerification.requestCode()
        state.update { it.copy(prompt = EmailCodePrompt(demoCode)) }
    }

    fun verifyEmail(code: String) = confirmCode(code, emailVerification::verify)

    fun requestEmailChange() {
        val email = state.value.newEmail.trim()
        if (!sessions.state.value.canOpenProfile || email.isEmpty()) return
        submit(EmailOperation.RequestChange) {
            val demoCode = checkNotNull(accounts.requestEmailChange(email))
            if (!sessions.state.value.canOpenProfile) return@submit
            state.update { it.copy(prompt = EmailCodePrompt(demoCode)) }
        }
    }

    fun confirmEmailChange(code: String) {
        if (!sessions.state.value.canOpenProfile || code.length != 6) return
        confirmCode(code) { accounts.verifyEmail(it).message }
    }

    private fun confirmCode(code: String, confirm: suspend (String) -> String) {
        if (code.isBlank() || state.value.prompt == null) return
        submit(EmailOperation.Confirm) {
            val message = confirm(code)
            state.update { it.copy(completionMessage = message) }
        }
    }

    fun clearError() = state.update { it.copy(error = null) }

    private fun submit(operation: EmailOperation, request: suspend () -> Unit) {
        val current = state.value
        if (current.busy) return
        state.value = current.copy(
            operation = operation,
            error = null,
            completionMessage = null,
            prompt = current.prompt.takeIf { operation == EmailOperation.Confirm },
        )
        viewModelScope.launch {
            try {
                request()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.w("Email operation failed: %s", operation.name)
                val message = error.toOperationError()
                state.update { it.copy(error = message) }
            } finally {
                state.update { it.copy(operation = null) }
            }
        }
    }

    private companion object {
        const val NewEmailKey = "new_email"
    }
}
