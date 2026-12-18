package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.domain.session.SessionManager
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class SwitchBackendUseCase @Inject constructor(
    private val repository: DeveloperToolsRepository,
    private val sessions: SessionManager,
    private val lab: LabGeneration,
    private val sessionRepository: SessionRepository,
) {
    suspend operator fun invoke(url: String): String {
        val candidate = repository.prepareBackend(url)
        return sessionRepository.withSessionAccess {
            if (candidate.url != repository.backendUrl) {
                withContext(NonCancellable) {
                    sessions.clear()
                    candidate.activate()
                    lab.advance()
                }
            }
            repository.backendUrl
        }
    }
}
