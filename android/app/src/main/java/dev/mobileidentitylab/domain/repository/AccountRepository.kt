package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.MfaSetupResponse
import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse

interface AccountRepository {
    suspend fun enrollMfa(): MfaSetupResponse
    suspend fun confirmMfaEnrollment(code: String): Boolean?
    suspend fun verifyMfa(challengeId: String, code: String): SessionResponse
    suspend fun startAccountRecovery(email: String): String?
    suspend fun completeAccountRecovery(email: String, code: String, newPassword: String): String
    suspend fun verifyEmail(code: String? = null): OperationResponse
    suspend fun requestEmailChange(newEmail: String): String?
    suspend fun simulateAgeAssuranceScenario(scenario: String): String
}
