package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.dto.*
import dev.mobileidentitylab.domain.repository.AccountRepository
import javax.inject.Inject

class AccountRepositoryImpl @Inject constructor(private val apiProvider: IdentityApiProvider) : AccountRepository {
    override suspend fun enrollMfa() = apiProvider.services().account.enrollMfa().requireBody()
    override suspend fun confirmMfaEnrollment(request: MfaEnrollmentConfirmationRequest) = apiProvider.services().account.confirmMfaEnrollment(request).requireBody()
    override suspend fun verifyMfa(request: MfaVerificationRequest) = apiProvider.services().account.verifyMfa(request).requireBody()
    override suspend fun startAccountRecovery(request: EmailRequest) = apiProvider.services().account.startAccountRecovery(request).requireBody()
    override suspend fun completeAccountRecovery(request: RecoveryCompletionRequest) = apiProvider.services().account.completeAccountRecovery(request).requireBody()
    override suspend fun verifyEmail(request: EmailVerificationRequest) = apiProvider.services().account.verifyEmail(request).requireBody()
    override suspend fun requestEmailChange(request: EmailChangeRequest) = apiProvider.services().account.requestEmailChange(request).requireBody()
    override suspend fun simulateAgeAssuranceScenario(request: AgeAssuranceScenarioRequest) = apiProvider.services().account.simulateAgeAssuranceScenario(request).requireBody()
}
