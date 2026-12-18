package dev.mobileidentitylab.presentation.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.data.remote.dto.ProfileResponse
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.domain.usecase.LoadProtectedProfileUseCase
import dev.mobileidentitylab.presentation.components.UiText
import dev.mobileidentitylab.presentation.components.toOperationError
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class ProfileViewModel @Inject constructor(
    private val loadProfile: LoadProtectedProfileUseCase,
    private val sessions: SessionManager,
    private val lab: LabGeneration,
) : ViewModel() {
    private data class Owner(val accountId: String?, val email: String?, val generation: Long)
    private data class Request(
        val owner: Owner? = null,
        val details: ProfileResponse? = null,
        val loading: Boolean = false,
        val error: UiText? = null,
    )

    private val request = MutableStateFlow(Request())
    private var loadJob: Job? = null
    val uiState = combine(sessions.state, lab.state, request) { session, generation, current ->
        val visible = current.takeIf { it.owner == owner(session, generation) }
        ProfileUiState(
            session = session,
            details = visible?.details,
            loading = visible?.loading == true,
            error = visible?.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState(session = sessions.state.value))

    init {
        viewModelScope.launch {
            combine(sessions.state, lab.state, ::owner).collect { activeOwner ->
                val requestedOwner = request.value.owner
                if (requestedOwner != null && requestedOwner != activeOwner) {
                    loadJob?.cancel()
                    request.value = Request()
                }
            }
        }
    }

    fun load(strategy: RefreshStrategy, rotateRefreshToken: Boolean, retry: Boolean = false) {
        val requestedOwner = owner(sessions.state.value, lab.state.value) ?: return
        val current = request.value
        if (current.owner == requestedOwner && (current.loading || !retry)) return
        loadJob?.cancel()
        request.value = Request(owner = requestedOwner, loading = true)

        loadJob = viewModelScope.launch {
            try {
                val result = loadProfile(strategy, rotateRefreshToken)
                if (requestedOwner == owner(sessions.state.value, lab.state.value)) {
                    request.value = Request(owner = requestedOwner, details = result)
                } else {
                    request.value = Request()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                val message = error.toOperationError()
                request.value = Request(owner = requestedOwner, error = message)
            }
        }
    }

    fun clearError() = request.update { it.copy(error = null) }

    private fun owner(session: SessionSnapshot, generation: Long): Owner? =
        if (session.canOpenProfile) Owner(session.accountId ?: session.userId, session.email, generation) else null
}
