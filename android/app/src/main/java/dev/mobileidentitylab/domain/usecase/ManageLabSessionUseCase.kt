package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.domain.session.SessionManager
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class ManageLabSessionUseCase @Inject constructor(
    private val tools: DeveloperToolsRepository,
    private val sessionRepository: SessionRepository,
    private val sessions: SessionManager,
    private val lab: LabGeneration,
) {
    suspend fun expire() = applySessionEnd(tools::expireSession)
    suspend fun revoke() = applySessionEnd(tools::revokeSession)

    suspend fun reset() = sessionRepository.withSessionAccess {
        val result = tools.resetLab()
        withContext(NonCancellable) {
            lab.advance()
            val status = result.sessionStatus
            if (status == null) sessions.clear() else sessions.endSession(status, result.message)
        }
    }

    private suspend fun applySessionEnd(operation: suspend () -> OperationResponse) = sessionRepository.withSessionAccess {
        val result = operation()
        withContext(NonCancellable) {
            result.sessionStatus?.let { sessions.endSession(it, result.message) }
            Unit
        }
    }
}
