package dev.mobileidentitylab.presentation.feature.ageassurance

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.presentation.components.UiText
import dev.mobileidentitylab.presentation.components.toOperationError
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class AgeAssuranceViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val state = MutableStateFlow(
        AgeAssuranceUiState(
            scenario = AgeScenario.entries.firstOrNull {
                it.wireValue == savedStateHandle.get<String>(ScenarioKey)
            } ?: AgeScenario.Ages16To17,
        ),
    )
    val uiState = state.asStateFlow()

    fun selectScenario(scenario: AgeScenario) {
        if (state.value.running) return
        savedStateHandle[ScenarioKey] = scenario.wireValue
        state.update { it.copy(scenario = scenario) }
    }

    fun runDemo() {
        val current = state.value
        if (current.running) return
        state.value = current.copy(running = true, error = null, resultMessage = null)
        viewModelScope.launch {
            try {
                val message = accounts.simulateAgeAssuranceScenario(current.scenario.wireValue)
                state.update { it.copy(resultMessage = message) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                val message = error.toOperationError()
                state.update { it.copy(error = message) }
            } finally {
                state.update { it.copy(running = false) }
            }
        }
    }

    fun clearError() = state.update { it.copy(error = null) }

    private companion object {
        const val ScenarioKey = "age_scenario"
    }
}
