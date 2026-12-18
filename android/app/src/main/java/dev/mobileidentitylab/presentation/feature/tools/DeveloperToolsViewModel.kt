package dev.mobileidentitylab.presentation.feature.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.presentation.components.UiText
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class DeveloperToolsViewModel @Inject constructor(
    private val repository: DeveloperToolsRepository,
    private val lab: LabGeneration,
) : ViewModel() {
    private val state = MutableStateFlow(DeveloperToolsUiState(generation = lab.state.value))
    val uiState = combine(lab.state, state) { generation, result ->
        result.takeIf { it.generation == generation } ?: DeveloperToolsUiState(generation = generation)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, state.value)

    fun checkBackend() {
        val generation = lab.state.value
        val current = state.value.takeIf { it.generation == generation } ?: DeveloperToolsUiState(generation = generation)
        if (current.checking) return
        val url = repository.backendUrl
        state.value = current.copy(checking = true, error = null)
        viewModelScope.launch {
            if (generation != lab.state.value) return@launch
            val status = try {
                repository.checkBackendConnection()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                BackendConnectionStatus.Unavailable("Backend check failed")
            }
            update(generation) {
                val error = if (status is BackendConnectionStatus.Unavailable) {
                    UiText.Resource(R.string.couldn_t_reach_the_demo_backend)
                } else null
                it.copy(checkedUrl = url, backendStatus = status, error = error, checking = false)
            }
        }
    }

    fun clearError() = update(lab.state.value) { it.copy(error = null) }

    private inline fun update(generation: Long, transform: (DeveloperToolsUiState) -> DeveloperToolsUiState) {
        state.update { if (it.generation == generation && lab.state.value == generation) transform(it) else it }
    }
}
