package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.TokenStorage
import javax.inject.Inject

internal class VerifyEmailUseCase @Inject constructor(
    private val authentication: AuthenticationRepository,
    private val accounts: AccountRepository,
    private val sessions: SessionManager,
    private val tokenStorage: TokenStorage,
) {
    suspend fun confirmChange(code: String): String {
        val owner = checkNotNull(sessions.state.value.accountId)
        val result = accounts.verifyEmail(code.trim())
        check(!result.simulated && result.accountId == owner)
        sessions.updateEmail(owner, checkNotNull(result.email))
        return result.message
    }

    suspend fun requestCode(): String? =
        if (sessions.state.value.status == PendingEmailVerification) authentication.verifyEmail().demoCode
        else accounts.verifyEmail().demoCode

    suspend fun verify(code: String): String {
        val normalizedCode = code.trim()
        val pending = sessions.state.value
        if (pending.status != PendingEmailVerification) return accounts.verifyEmail(normalizedCode).message

        val mode = tokenStorage.selectedMode()
        val result = authentication.verifyEmail(normalizedCode)
        val current = sessions.state.value
        check(current.status == PendingEmailVerification && current.userId == pending.userId)
        sessions.acceptSession(
            SessionResponse(
                simulated = false,
                message = result.message,
                authenticated = true,
                userId = current.userId,
                accountId = current.accountId,
                email = current.email,
                sessionStatus = "authenticated",
            ),
            mode,
            expiresAt = current.expiresAt,
        )
        return result.message
    }

    private companion object {
        const val PendingEmailVerification = "email_verification_required"
    }
}
