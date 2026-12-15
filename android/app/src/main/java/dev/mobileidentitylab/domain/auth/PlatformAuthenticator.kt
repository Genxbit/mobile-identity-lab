package dev.mobileidentitylab.domain.auth

import dev.mobileidentitylab.domain.model.AuthenticationMethod
import javax.inject.Inject

data class PlatformAuthResult(val simulated: Boolean, val assertion: Map<String, Any?>, val message: String)

/** Replace with Credential Manager and real provider SDK adapters in later phases. */
interface PlatformAuthenticator {
    suspend fun authenticate(method: AuthenticationMethod, email: String, challenge: String? = null): PlatformAuthResult
}

class StubPlatformAuthenticator @Inject constructor() : PlatformAuthenticator {
    override suspend fun authenticate(method: AuthenticationMethod, email: String, challenge: String?): PlatformAuthResult {
        require(method != AuthenticationMethod.PASSKEY) { "Passkeys use Credential Manager and cannot use the provider stub" }
        return PlatformAuthResult(
            true,
            mapOf("simulated" to true, "method" to method.name, "challengeReceived" to (challenge != null)),
            "${method.name} platform operation is simulated; no provider verification ran",
        )
    }

}

/** Boundary for AppAuth or another established OIDC client talking directly to an external IdP. */
interface OidcPkceClient {
    suspend fun startAuthorization(): OidcAuthorizationResult
}

sealed interface OidcAuthorizationResult {
    data class AuthorizationCode(val code: String, val codeVerifier: String) : OidcAuthorizationResult
    data object NotConfigured : OidcAuthorizationResult
}

class StubOidcPkceClient @Inject constructor() : OidcPkceClient {
    override suspend fun startAuthorization(): OidcAuthorizationResult = OidcAuthorizationResult.NotConfigured
}
