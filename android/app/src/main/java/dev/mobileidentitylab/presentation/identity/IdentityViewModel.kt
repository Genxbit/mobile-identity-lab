package dev.mobileidentitylab.presentation.identity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.usecase.CheckBackendConnectionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class IdentityUiState(
    val backendMessage: String = "Not checked yet",
    val isLoading: Boolean = false,
)

@HiltViewModel
class IdentityViewModel @Inject constructor(
    private val checkBackendConnectionUseCase: CheckBackendConnectionUseCase,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(IdentityUiState())
    val uiState = mutableUiState.asStateFlow()

    fun checkBackendConnection() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true) }
            try {
                val status = checkBackendConnectionUseCase()
                if (status is BackendConnectionStatus.Available) {
                    Timber.i("Backend connection check succeeded")
                }
                mutableUiState.update {
                    it.copy(backendMessage = status.toMessage(), isLoading = false)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                Timber.w(exception, "Backend connection check failed")
                mutableUiState.update { it.copy(backendMessage = "Unavailable", isLoading = false) }
            }
        }
    }

    private fun BackendConnectionStatus.toMessage(): String = when (this) {
        is BackendConnectionStatus.Available -> "Available (HTTP $httpCode)"
        is BackendConnectionStatus.Unavailable -> description
    }
}
