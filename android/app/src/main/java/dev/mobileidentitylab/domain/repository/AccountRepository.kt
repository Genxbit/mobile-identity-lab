package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.*

interface AccountRepository {
    suspend fun enrollMfa(): MfaSetupResponse
    suspend fun confirmMfaEnrollment(request: MfaEnrollmentConfirmationRequest): OperationResponse
    suspend fun verifyMfa(request: MfaVerificationRequest): SessionResponse
    suspend fun startAccountRecovery(request: EmailRequest): OperationResponse
    suspend fun completeAccountRecovery(request: RecoveryCompletionRequest): OperationResponse
    suspend fun verifyEmail(request: EmailVerificationRequest): OperationResponse
    suspend fun requestEmailChange(request: EmailChangeRequest): CodeResponse
    suspend fun simulateAgeAssuranceScenario(request: AgeAssuranceScenarioRequest): OperationResponse
}
