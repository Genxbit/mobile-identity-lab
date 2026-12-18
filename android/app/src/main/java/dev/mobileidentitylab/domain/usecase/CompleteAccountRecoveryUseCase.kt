package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.SessionManager
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

internal class CompleteAccountRecoveryUseCase @Inject constructor(
    private val accounts: AccountRepository,
    private val sessionRepository: SessionRepository,
    private val sessions: SessionManager,
) {
    suspend operator fun invoke(email: String, code: String, password: String): String {
        val result = accounts.completeAccountRecovery(email, code.trim(), password)
        val activeSession = sessions.state.value
        if (!activeSession.authenticated || !email.equals((activeSession.email ?: activeSession.userId)?.trim(), ignoreCase = true)) return result

        try {
            sessionRepository.withSessionAccess {
                if (sessions.state.value == activeSession && !sessionRepository.getSession().authenticated &&
                    sessions.state.value == activeSession
                ) {
                    sessions.clear()
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Validate local credentials on the next server request if the check is unavailable.
        }
        return result
    }
}
