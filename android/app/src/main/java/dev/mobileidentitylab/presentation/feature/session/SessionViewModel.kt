package dev.mobileidentitylab.presentation.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.presentation.components.defaultOperationError
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class SessionViewModel @Inject constructor(
    private val tokenStorage: TokenStorage,
    private val tools: DeveloperToolsRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(SessionPreferencesUiState(saving = true))
    val uiState = mutableUiState.asStateFlow()

    init {
        updateStorage { tokenStorage.selectedMode() }
    }

    suspend fun checkLabControls() {
        val backend = tools.backendUrl
        mutableUiState.update { it.copy(labControlsAvailable = null) }
        val available = try {
            (tools.checkBackendConnection() as? BackendConnectionStatus.Available)?.labControlsEnabled == true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            false
        }
        if (tools.backendUrl == backend) {
            mutableUiState.update { it.copy(labControlsAvailable = available) }
        }
    }

    fun selectStorage(mode: TokenStorageMode) {
        if (uiState.value.saving) return
        updateStorage {
            tokenStorage.selectMode(mode)
            mode
        }
    }

    private fun updateStorage(action: suspend () -> TokenStorageMode) {
        mutableUiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val storage = action()
                mutableUiState.update { it.copy(storage = storage) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                mutableUiState.update { it.copy(error = defaultOperationError) }
            } finally {
                mutableUiState.update { it.copy(saving = false) }
            }
        }
    }

    fun clearError() = mutableUiState.update { it.copy(error = null) }
}
