package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.TokenStorage
import javax.inject.Inject

internal class MissingMfaChallengeException : IllegalStateException()

internal class MfaUseCase @Inject constructor(
    private val accounts: AccountRepository,
    private val sessions: SessionManager,
    private val tokenStorage: TokenStorage,
) {
    suspend fun confirmEnrollment(code: String) {
        val session = sessions.state.value
        check(session.authenticated)
        accounts.confirmMfaEnrollment(code.trim())?.let { sessions.updateMfaStatus(session.accountId ?: session.userId, it) }
    }

    suspend fun cancelChallenge() {
        val session = sessions.state.value
        if (session.requiresMfa || session.status == "mfa_pending") sessions.clear()
    }

    suspend fun verifyChallenge(code: String) {
        val challengeId = sessions.state.value.challengeId?.takeIf { it.isNotBlank() }
            ?: throw MissingMfaChallengeException()
        val mode = tokenStorage.selectedMode()
        val result = accounts.verifyMfa(challengeId, code.trim())
        check(sessions.state.value.challengeId == challengeId)
        sessions.acceptSession(result, mode)
    }
}
