package dev.mobileidentitylab.presentation.identity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.data.remote.dto.*
import dev.mobileidentitylab.domain.auth.OidcAuthorizationResult
import dev.mobileidentitylab.domain.auth.OidcPkceClient
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.domain.repository.ProfileRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.domain.usecase.FacebookSignInUseCase
import dev.mobileidentitylab.domain.usecase.GoogleSignInUseCase
import dev.mobileidentitylab.domain.usecase.PasskeyAuthenticationUseCase
import dev.mobileidentitylab.domain.usecase.PasskeyRegistrationUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class IdentityUiState(
    val backendUrl: String = BuildConfig.API_BASE_URL,
    val backendMessage: String = "Not checked yet",
    val isLoading: Boolean = false,
    val message: String = "Choose an authentication method to begin. All flows are simulated.",
    val session: SessionSnapshot = SessionSnapshot(),
    val method: AuthenticationMethod = AuthenticationMethod.EMAIL_PASSWORD,
    val tokenStorage: TokenStorageMode = TokenStorageMode.IN_MEMORY,
    val refreshStrategy: RefreshStrategy = RefreshStrategy.MANUAL,
    val rotateRefreshToken: Boolean = true,
    val validateNonce: Boolean = true,
    val requireMfa: Boolean = false,
    val demoCode: String? = null,
    val profile: Map<String, String> = emptyMap(),
    val features: Map<String, String> = DEFAULT_FEATURES,
    val events: List<String> = listOf("Lab ready — simulated functionality only"),
) {
    companion object {
        val DEFAULT_FEATURES = mapOf(
            "email_password" to "stubbed", "passkeys" to "stubbed", "google_sign_in" to "stubbed",
            "facebook_login" to "stubbed", "oidc_pkce" to "external-authorization-server-required",
            "token_storage" to "stubbed", "refresh_rotation" to "stubbed", "mfa" to "stubbed",
            "account_recovery" to "stubbed", "email_management" to "stubbed", "age_assurance" to "stubbed",
            "protected_profile" to "stubbed",
        )
    }
}

@HiltViewModel
class IdentityViewModel @Inject constructor(
    private val authenticationRepository: AuthenticationRepository,
    private val sessionRepository: SessionRepository,
    private val accountRepository: AccountRepository,
    private val profileRepository: ProfileRepository,
    private val developerToolsRepository: DeveloperToolsRepository,
    private val passkeyRegistration: PasskeyRegistrationUseCase,
    private val passkeyAuthentication: PasskeyAuthenticationUseCase,
    private val googleSignIn: GoogleSignInUseCase,
    private val facebookSignIn: FacebookSignInUseCase,
    private val oidcPkceClient: OidcPkceClient,
    private val sessionManager: SessionManager,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(IdentityUiState())
    val uiState = mutableUiState.asStateFlow()
    private var proactiveRefresh: Job? = null

    init {
        configureBackendUrl(BuildConfig.API_BASE_URL)
        viewModelScope.launch { sessionManager.state.collect { snapshot -> mutableUiState.update { it.copy(session = snapshot) } } }
    }

    fun configureBackendUrl(url: String) {
        try {
            require(url.startsWith("http://") || url.startsWith("https://"))
            developerToolsRepository.configureBaseUrl(url)
            mutableUiState.update { it.copy(backendUrl = url.trimEnd('/')) }
            event("Backend URL updated")
        } catch (_: IllegalArgumentException) {
            mutableUiState.update { it.copy(message = "Enter a valid HTTP or HTTPS backend URL") }
        }
    }

    fun checkBackend() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true) }
            val status = try { developerToolsRepository.checkBackendConnection() }
            catch (cancellation: CancellationException) { throw cancellation }
            catch (_: Exception) { null }
            mutableUiState.update { it.copy(isLoading = false, backendMessage = if (status is BackendConnectionStatus.Available) "Available (HTTP ${status.httpCode})" else "Unavailable — check server and URL") }
            event(if (status is BackendConnectionStatus.Available) "Backend health check completed" else "Backend health check failed")
        }
    }

    fun selectMethod(method: AuthenticationMethod) = mutableUiState.update { it.copy(method = method) }
    fun selectStorage(mode: TokenStorageMode) = mutableUiState.update { it.copy(tokenStorage = mode) }
    fun selectRefreshStrategy(strategy: RefreshStrategy) {
        mutableUiState.update { it.copy(refreshStrategy = strategy) }
        if (strategy == RefreshStrategy.PROACTIVE && uiState.value.session.authenticated) scheduleProactiveRefresh()
        else proactiveRefresh?.cancel()
    }
    fun setRotateRefreshToken(enabled: Boolean) = mutableUiState.update { it.copy(rotateRefreshToken = enabled) }
    fun setValidateNonce(enabled: Boolean) = mutableUiState.update { it.copy(validateNonce = enabled) }
    fun setRequireMfa(enabled: Boolean) = mutableUiState.update { it.copy(requireMfa = enabled) }

    fun register(email: String, password: String) = submit("Email registration") {
        authenticationRepository.register(CredentialsRequest(email, password, uiState.value.requireMfa))
    }

    fun login(email: String, password: String) {
        when (uiState.value.method) {
            AuthenticationMethod.EMAIL_PASSWORD -> submit("Email login") {
                authenticationRepository.login(CredentialsRequest(email, password, uiState.value.requireMfa))
            }
            AuthenticationMethod.PASSKEY -> submit("Passkey login") { passkeyAuthentication(email, uiState.value.requireMfa) }
            AuthenticationMethod.GOOGLE -> submit("Google Sign-In") {
                googleSignIn(email, uiState.value.validateNonce, uiState.value.requireMfa)
            }
            AuthenticationMethod.FACEBOOK -> submit("Facebook Login") {
                facebookSignIn(email, uiState.value.requireMfa)
            }
            AuthenticationMethod.OIDC_PKCE -> startOidcAuthorization()
        }
    }

    fun registerPasskey(email: String) = submit("Passkey registration") { passkeyRegistration(email) }
    fun refreshSession() = submit("Session refresh") { sessionRepository.refreshSession(RefreshSessionRequest(uiState.value.rotateRefreshToken)) }
    fun loadSession() = submit("Session status") { sessionRepository.getSession() }

    fun loadProtectedProfile() = submit("Protected profile") {
        try { profileRepository.getProtectedProfile() }
        catch (cancellation: CancellationException) { throw cancellation }
        catch (error: Exception) {
            if (uiState.value.refreshStrategy != RefreshStrategy.REACTIVE) throw error
            val refreshed = sessionRepository.refreshSession(RefreshSessionRequest(uiState.value.rotateRefreshToken))
            sessionManager.acceptSession(refreshed, uiState.value.tokenStorage)
            profileRepository.getProtectedProfile()
        }
    }

    fun logout() = submit("Logout") { sessionRepository.logout() }
    fun expireSession() = submit("Session expiration") { developerToolsRepository.expireSession() }
    fun revokeSession() = submit("Session revocation") { developerToolsRepository.revokeSession() }
    fun enrollMfa() = submit("MFA enrollment") { accountRepository.enrollMfa() }
    fun createMfaChallenge() = submit("MFA challenge") { accountRepository.createMfaChallenge() }
    fun verifyMfa(code: String) = submit("MFA verification") { accountRepository.verifyMfa(MfaVerificationRequest(code)) }
    fun startAccountRecovery(email: String) = submit("Account recovery") { accountRepository.startAccountRecovery(EmailRequest(email)) }
    fun completeAccountRecovery(email: String, code: String) = submit("Recovery completion") {
        accountRepository.completeAccountRecovery(RecoveryCompletionRequest(email, code))
    }
    fun startEmailVerification() = submit("Email verification") { accountRepository.verifyEmail(EmailVerificationRequest()) }
    fun verifyEmail(code: String) = submit("Email verification") { accountRepository.verifyEmail(EmailVerificationRequest(code)) }
    fun requestEmailChange(newEmail: String) = submit("Email change") { accountRepository.requestEmailChange(EmailChangeRequest(newEmail)) }
    fun testAgeAssurance(ageSignal: String) = submit("Age assurance account link") { accountRepository.linkAgeAssuranceAccount(AgeAssuranceRequest(ageSignal)) }
    fun loadCapabilities() = submit("Lab capabilities") { developerToolsRepository.getCapabilities() }
    fun resetLab() = submit("Lab reset") { developerToolsRepository.resetLab() }

    private fun startOidcAuthorization() {
        submit("OIDC/PKCE") {
            when (oidcPkceClient.startAuthorization()) {
                OidcAuthorizationResult.NotConfigured -> OperationResponse(message = "OIDC/PKCE requires an external authorization server; no sign-in fallback was used")
                is OidcAuthorizationResult.AuthorizationCode -> OperationResponse(message = "External OIDC authorization returned a code; token exchange is not implemented in Phase 2")
            }
        }
    }

    private fun submit(label: String, operation: suspend () -> IdentityApiResult) {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true) }
            try {
                val result = operation()
                when (result) {
                    is SessionResponse -> {
                        sessionManager.acceptSession(result, uiState.value.tokenStorage)
                        if (result.authenticated) scheduleProactiveRefresh()
                    }
                    is OperationResponse -> result.sessionStatus?.let { status ->
                        sessionManager.endSession(status, result.message)
                        proactiveRefresh?.cancel()
                    }
                    is CodeResponse -> result.demoCode?.let { code -> mutableUiState.update { it.copy(demoCode = code) } }
                    is ProfileResponse -> mutableUiState.update { it.copy(profile = result.profile) }
                    is CapabilitiesResponse -> mutableUiState.update { it.copy(features = result.capabilities) }
                    is PasskeyOptionsResponse, is NonceResponse -> Unit
                }
                mutableUiState.update { it.copy(message = result.message) }
                event("$label: completed (${if (result.simulated) "simulated" else "real"})")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                failed(label)
            } finally {
                mutableUiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun scheduleProactiveRefresh() {
        if (uiState.value.refreshStrategy != RefreshStrategy.PROACTIVE) return
        proactiveRefresh?.cancel()
        proactiveRefresh = viewModelScope.launch {
            delay(240_000)
            try {
                val refreshed = sessionRepository.refreshSession(RefreshSessionRequest(uiState.value.rotateRefreshToken))
                sessionManager.acceptSession(refreshed, uiState.value.tokenStorage)
                mutableUiState.update { it.copy(message = refreshed.message) }
                event("Session refresh: completed (simulated)")
            } catch (cancellation: CancellationException) { throw cancellation }
            catch (_: Exception) { failed("Session refresh") }
        }
    }

    private fun failed(label: String) {
        Timber.w("Identity lab operation failed: $label")
        mutableUiState.update { it.copy(message = "$label failed; check the backend, current state, and demo inputs") }
        event("$label: failed; details omitted")
    }

    private fun event(message: String) = mutableUiState.update { it.copy(events = (it.events + message).takeLast(30)) }

    fun clearCredentials() {
        viewModelScope.launch { sessionManager.clear(); event("Local credentials cleared") }
    }
}
