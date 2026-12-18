package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.dto.AgeAssuranceScenarioRequest
import dev.mobileidentitylab.data.remote.dto.EmailChangeRequest
import dev.mobileidentitylab.data.remote.dto.EmailRequest
import dev.mobileidentitylab.data.remote.dto.EmailVerificationRequest
import dev.mobileidentitylab.data.remote.dto.MfaEnrollmentConfirmationRequest
import dev.mobileidentitylab.data.remote.dto.MfaVerificationRequest
import dev.mobileidentitylab.data.remote.dto.RecoveryCompletionRequest
import dev.mobileidentitylab.domain.repository.AccountRepository
import javax.inject.Inject

class AccountRepositoryImpl @Inject constructor(private val apiProvider: IdentityApiProvider) : AccountRepository {
    private val api get() = apiProvider.services().account

    override suspend fun enrollMfa() = api.enrollMfa().requireBody()

    override suspend fun confirmMfaEnrollment(code: String) =
        api.confirmMfaEnrollment(MfaEnrollmentConfirmationRequest(code)).requireBody().mfaEnabled

    override suspend fun verifyMfa(challengeId: String, code: String) =
        api.verifyMfa(MfaVerificationRequest(challengeId, code)).requireBody()

    override suspend fun startAccountRecovery(email: String) =
        api.startAccountRecovery(EmailRequest(email)).requireBody().demoCode

    override suspend fun completeAccountRecovery(email: String, code: String, newPassword: String) =
        api.completeAccountRecovery(RecoveryCompletionRequest(email, code, newPassword)).requireBody().message

    override suspend fun verifyEmail(code: String?) =
        api.verifyEmail(EmailVerificationRequest(code)).requireBody()

    override suspend fun requestEmailChange(newEmail: String) =
        api.requestEmailChange(EmailChangeRequest(newEmail)).requireBody().demoCode

    override suspend fun simulateAgeAssuranceScenario(scenario: String) =
        api.simulateAgeAssuranceScenario(AgeAssuranceScenarioRequest(scenario)).requireBody().message
}
