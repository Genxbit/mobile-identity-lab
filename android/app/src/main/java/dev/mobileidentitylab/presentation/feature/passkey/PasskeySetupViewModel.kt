package dev.mobileidentitylab.presentation.feature.passkey

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.R
import dev.mobileidentitylab.data.auth.PasskeyProviderException
import dev.mobileidentitylab.data.auth.PasskeyUnavailableException
import dev.mobileidentitylab.data.auth.PasskeyUserCancelledException
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.usecase.PasskeyRegistrationUseCase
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
internal class PasskeySetupViewModel @Inject constructor(
    private val registerPasskey: PasskeyRegistrationUseCase,
    private val sessions: SessionManager,
    private val lab: LabGeneration,
) : ViewModel() {
    private data class Registration(
        val running: Boolean = false,
        val registeredGeneration: Long? = null,
        val error: UiText? = null,
    )

    private val registration = MutableStateFlow(Registration())
    val uiState = combine(sessions.state, lab.state, registration) { session, generation, current ->
        PasskeySetupUiState(
            userId = session.userId,
            signedIn = session.canOpenProfile,
            registered = current.registeredGeneration == generation,
            registering = current.running,
            error = current.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PasskeySetupUiState())

    fun register(activity: Activity) {
        val generation = lab.state.value
        if (!sessions.state.value.canOpenProfile || registration.value.running ||
            registration.value.registeredGeneration == generation
        ) return

        registration.update { it.copy(running = true, error = null) }
        viewModelScope.launch {
            try {
                registerPasskey(activity)
                if (lab.state.value == generation) {
                    registration.update { it.copy(registeredGeneration = generation) }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: PasskeyUserCancelledException) {
                // The user closed the credential picker.
            } catch (_: PasskeyUnavailableException) {
                fail(UiText.Resource(R.string.no_passkey_available_for_this_app))
            } catch (_: PasskeyProviderException) {
                fail(UiText.Resource(R.string.passkey_provider_unavailable))
            } catch (error: Exception) {
                fail(error.toOperationError())
            } finally {
                registration.update { it.copy(running = false) }
            }
        }
    }

    fun clearError() = registration.update { it.copy(error = null) }

    private fun fail(error: UiText) {
        registration.update { it.copy(error = error) }
    }
}
