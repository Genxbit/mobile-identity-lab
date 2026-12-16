package dev.mobileidentitylab.presentation.identity

import android.app.Activity
import dev.mobileidentitylab.data.auth.PasskeyProviderException
import dev.mobileidentitylab.data.auth.PasskeyUnavailableException
import dev.mobileidentitylab.data.auth.PasskeyUserCancelledException
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.R
import dev.mobileidentitylab.data.repository.ApiResponseException
import dev.mobileidentitylab.data.remote.dto.*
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
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.usecase.FacebookSignInUseCase
import dev.mobileidentitylab.domain.usecase.GoogleSignInUseCase
import dev.mobileidentitylab.domain.usecase.PasskeyAuthenticationUseCase
import dev.mobileidentitylab.domain.usecase.PasskeyRegistrationUseCase
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

data class IdentityUiState(
    val backendUrl: String = BuildConfig.API_BASE_URL,
    val backendMessage: String = "",
    val isLoading: Boolean = false,
    val loadingOperation: String? = null,
    val operationFailed: Boolean = false,
    val operationErrorMessage: String? = null,
    val message: String = "",
    val session: SessionSnapshot = SessionSnapshot(),
    val method: AuthenticationMethod = AuthenticationMethod.EMAIL_PASSWORD,
    val tokenStorage: TokenStorageMode = TokenStorageMode.IN_MEMORY,
    val tokenExpiresInSeconds: Long? = null,
    val refreshStrategy: RefreshStrategy = RefreshStrategy.MANUAL,
    val rotateRefreshToken: Boolean = true,
    val demoCode: String? = null,
    val mfaSetupSecret: String? = null,
    val mfaProvisioningUri: String? = null,
    val mfaEnabled: Boolean = false,
    val profile: Map<String, String> = emptyMap(),
    val protectedProfile: Map<String, String>? = null,
    val demoPasskeyEmail: String? = null,
    val features: Map<String, String> = DEFAULT_FEATURES,
    val events: List<String> = emptyList(),
    val oidcNonce: String? = null,
    val oidcConfigured: Boolean = BuildConfig.OIDC_ISSUER.isNotBlank() && BuildConfig.OIDC_CLIENT_ID.isNotBlank(),
    val googleConfigured: Boolean = BuildConfig.GOOGLE_SERVER_CLIENT_ID.isNotBlank(),
    val facebookConfigured: Boolean = BuildConfig.FACEBOOK_APP_ID.isNotBlank() && BuildConfig.FACEBOOK_CLIENT_TOKEN.isNotBlank(),
) {
    companion object {
        val DEFAULT_FEATURES = mapOf(
            "email_password" to "implemented", "passkeys" to "implemented", "google_sign_in" to "configuration-required",
            "facebook_login" to "configuration-required", "oidc_pkce" to "configuration-required",
            "token_storage" to "stubbed", "refresh_rotation" to "stubbed", "mfa" to "implemented",
            "account_recovery" to "implemented", "email_management" to "stubbed", "age_assurance" to "stubbed",
            "protected_profile" to "implemented", "session" to "implemented", "refresh" to "implemented",
        )
    }
}

@HiltViewModel
class IdentityViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authenticationRepository: AuthenticationRepository,
    private val sessionRepository: SessionRepository,
    private val accountRepository: AccountRepository,
    private val profileRepository: ProfileRepository,
    private val developerToolsRepository: DeveloperToolsRepository,
    private val passkeyRegistration: PasskeyRegistrationUseCase,
    private val passkeyAuthentication: PasskeyAuthenticationUseCase,
    private val googleSignIn: GoogleSignInUseCase,
    private val facebookSignIn: FacebookSignInUseCase,
    private val sessionManager: SessionManager,
    private val tokenStorage: TokenStorage,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(
        IdentityUiState(
            backendMessage = context.getString(R.string.not_checked_yet),
            message = context.getString(R.string.initial_screen_message),
            events = listOf(context.getString(R.string.initial_event)),
        ),
    )
    val uiState = mutableUiState.asStateFlow()
    private var proactiveRefresh: Job? = null
    private val refreshMutex = Mutex()

    init {
        viewModelScope.launch {
            developerToolsRepository.configureBaseUrl(BuildConfig.API_BASE_URL)
            mutableUiState.update { it.copy(tokenStorage = tokenStorage.selectedMode()) }
            restoreSession()
            sessionManager.state.collect { snapshot ->
                mutableUiState.update { state ->
                    val sameSession = state.session.userId == snapshot.userId &&
                        state.session.status == snapshot.status
                    state.copy(
                        session = snapshot,
                        protectedProfile = state.protectedProfile.takeIf { sameSession },
                    )
                }
            }
        }
    }

    fun configureBackendUrl(url: String) {
        if (!url.startsWith("https://")) {
            mutableUiState.update { it.copy(message = context.getString(R.string.invalid_backend_url)) }
            return
        }
        val normalizedUrl = url.trimEnd('/')
        val originChanged = mutableUiState.value.backendUrl != normalizedUrl
        viewModelScope.launch {
            try {
                if (originChanged) {
                    proactiveRefresh?.cancel()
                    sessionManager.clear()
                    mutableUiState.update { it.copy(mfaEnabled = false) }
                }
                developerToolsRepository.configureBaseUrl(normalizedUrl)
                mutableUiState.update {
                    if (it.backendUrl == normalizedUrl) it
                    else it.copy(
                        backendUrl = normalizedUrl,
                        protectedProfile = null,
                        demoPasskeyEmail = null,
                        backendMessage = context.getString(R.string.not_checked_yet),
                    )
                }
                event(context.getString(R.string.backend_url_updated))
                mutableUiState.update { it.copy(tokenStorage = tokenStorage.selectedMode()) }
                if (!originChanged) restoreSession()
            } catch (_: IllegalArgumentException) {
                mutableUiState.update { it.copy(message = context.getString(R.string.invalid_backend_url)) }
            }
        }
    }

    fun checkBackend() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, loadingOperation = context.getString(R.string.check_health)) }
            val status = try { developerToolsRepository.checkBackendConnection() }
            catch (cancellation: CancellationException) { throw cancellation }
            catch (_: Exception) { null }
            mutableUiState.update {
                it.copy(
                    isLoading = false,
                    loadingOperation = null,
                    operationFailed = status !is BackendConnectionStatus.Available,
                    operationErrorMessage = if (status is BackendConnectionStatus.Available) null else context.getString(R.string.couldn_t_reach_the_demo_backend),
                    backendMessage = if (status is BackendConnectionStatus.Available) {
                        context.getString(R.string.available_http, status.httpCode)
                    } else context.getString(R.string.backend_unavailable),
                )
            }
            event(context.getString(if (status is BackendConnectionStatus.Available) R.string.backend_health_check_completed else R.string.backend_health_check_failed))
        }
    }

    fun selectMethod(method: AuthenticationMethod) = mutableUiState.update { it.copy(method = method) }
    fun selectStorage(mode: TokenStorageMode) {
        viewModelScope.launch {
            tokenStorage.selectMode(mode)
            mutableUiState.update { it.copy(tokenStorage = mode) }
        }
    }
    fun selectRefreshStrategy(strategy: RefreshStrategy) {
        mutableUiState.update { it.copy(refreshStrategy = strategy) }
        if (strategy == RefreshStrategy.PROACTIVE && uiState.value.session.authenticated) scheduleProactiveRefresh(uiState.value.tokenExpiresInSeconds)
        else proactiveRefresh?.cancel()
    }
    fun setRotateRefreshToken(enabled: Boolean) = mutableUiState.update { it.copy(rotateRefreshToken = enabled) }
    fun register(email: String, password: String) = submit(context.getString(R.string.email_registration_action)) {
        authenticationRepository.register(CredentialsRequest(email, password))
    }

    fun login(email: String, password: String, activity: Activity) {
        when (uiState.value.method) {
            AuthenticationMethod.EMAIL_PASSWORD -> submit(context.getString(R.string.email_login_action)) {
                authenticationRepository.login(CredentialsRequest(email, password))
            }
            AuthenticationMethod.PASSKEY -> submit(context.getString(R.string.passkey_login_action)) { passkeyAuthentication(activity) }
            AuthenticationMethod.GOOGLE -> submit(context.getString(R.string.google_sign_in_action)) {
                googleSignIn(activity)
            }
            AuthenticationMethod.FACEBOOK -> submit(context.getString(R.string.facebook_login_action)) {
                facebookSignIn(activity)
            }
            AuthenticationMethod.OIDC_PKCE -> startOidcAuthorization()
        }
    }

    fun registerPasskey(email: String, activity: Activity) = submit(context.getString(R.string.passkey_registration_action), onResult = {
        mutableUiState.update { it.copy(demoPasskeyEmail = email) }
    }) { passkeyRegistration(activity) }
    fun refreshSession() = submit(context.getString(R.string.session_refresh_action)) { refreshSessionTokens() }
    fun loadSession() = submit(context.getString(R.string.session_status_action)) { sessionRepository.getSession() }

    fun loadProtectedProfile() {
        val requestedState = uiState.value
        if (requestedState.isLoading) return
        mutableUiState.update { it.copy(protectedProfile = null) }
        submit(context.getString(R.string.protected_profile_action), onResult = { result ->
            mutableUiState.update {
                if (it.backendUrl == requestedState.backendUrl &&
                    it.session.userId == requestedState.session.userId
                ) it.copy(protectedProfile = result.profile) else it
            }
        }) {
            try { profileRepository.getProtectedProfile() }
            catch (cancellation: CancellationException) { throw cancellation }
            catch (error: ApiResponseException) {
                if (error.statusCode != 401 || uiState.value.refreshStrategy != RefreshStrategy.REACTIVE) throw error
                refreshSessionTokens()
                profileRepository.getProtectedProfile()
            }
        }
    }

    fun logout() = submit(context.getString(R.string.logout_action)) {
        try { sessionRepository.logout() } finally { proactiveRefresh?.cancel(); sessionManager.clear() }
    }
    fun expireSession() = submit(context.getString(R.string.session_expiration_action)) { developerToolsRepository.expireSession() }
    fun revokeSession() = submit(context.getString(R.string.session_revocation_action)) { developerToolsRepository.revokeSession() }
    fun enrollMfa() = submit(context.getString(R.string.mfa_enrollment_action), onResult = { result ->
        mutableUiState.update { it.copy(mfaSetupSecret = result.secret, mfaProvisioningUri = result.provisioningUri) }
    }) { accountRepository.enrollMfa() }
    fun confirmMfaEnrollment(code: String) = submit(context.getString(R.string.mfa_enrollment_action), onResult = {
        mutableUiState.update { it.copy(mfaSetupSecret = null, mfaProvisioningUri = null) }
    }) {
        accountRepository.confirmMfaEnrollment(MfaEnrollmentConfirmationRequest(code))
    }
    fun verifyMfa(code: String) = submit(context.getString(R.string.mfa_verification_action)) {
        val challengeId = uiState.value.session.challengeId
            ?: throw IllegalStateException(context.getString(R.string.mfa_challenge_missing))
        accountRepository.verifyMfa(MfaVerificationRequest(challengeId, code))
    }
    fun startAccountRecovery(email: String) = submit(context.getString(R.string.account_recovery_action)) { accountRepository.startAccountRecovery(EmailRequest(email)) }
    fun completeAccountRecovery(email: String, code: String, newPassword: String) = submit(context.getString(R.string.recovery_completion_action)) {
        accountRepository.completeAccountRecovery(RecoveryCompletionRequest(email, code, newPassword)).also {
            val currentEmail = uiState.value.session.userId?.trim()?.lowercase()
            if (uiState.value.session.authenticated && currentEmail == email.trim().lowercase()) {
                try {
                    if (!sessionRepository.getSession().authenticated) {
                        proactiveRefresh?.cancel()
                        sessionManager.clear()
                        mutableUiState.update { state -> state.copy(mfaEnabled = false) }
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // The recovery response is generic; validate local credentials on the next server request.
                }
            }
        }
    }
    fun startEmailVerification() = submit(context.getString(R.string.email_verification_action)) {
        val request = EmailVerificationRequest()
        if (uiState.value.session.needsEmailVerification) authenticationRepository.verifyEmail(request)
        else accountRepository.verifyEmail(request)
    }

    fun verifyEmail(code: String) = submit(context.getString(R.string.email_verification_action)) {
        val pendingRegistration = uiState.value.session.needsEmailVerification
        val result = if (pendingRegistration) {
            authenticationRepository.verifyEmail(EmailVerificationRequest(code))
        } else {
            accountRepository.verifyEmail(EmailVerificationRequest(code))
        }
        if (pendingRegistration) {
            sessionManager.acceptSession(
                SessionResponse(
                    simulated = false,
                    message = result.message,
                    authenticated = true,
                    userId = uiState.value.session.userId,
                    sessionStatus = "authenticated",
                ),
                uiState.value.tokenStorage,
            )
        }
        result
    }
    fun requestEmailChange(newEmail: String) = submit(context.getString(R.string.email_change_action)) { accountRepository.requestEmailChange(EmailChangeRequest(newEmail)) }
    fun testAgeAssurance(scenario: String) = submit(context.getString(R.string.age_assurance_simulation_action)) { accountRepository.simulateAgeAssuranceScenario(AgeAssuranceScenarioRequest(scenario)) }
    fun loadCapabilities() = submit(context.getString(R.string.lab_capabilities_action)) { developerToolsRepository.getCapabilities() }
    fun resetLab() = submit(context.getString(R.string.lab_reset_action), onResult = {
        mutableUiState.update { it.copy(demoPasskeyEmail = null, protectedProfile = null, mfaSetupSecret = null, mfaProvisioningUri = null, mfaEnabled = false) }
    }) {
        developerToolsRepository.resetLab().also { sessionManager.clear() }
    }

    private fun startOidcAuthorization() {
        submit(context.getString(R.string.oidc_pkce_action), onResult = { result ->
            mutableUiState.update { it.copy(oidcNonce = result.nonce) }
        }) { authenticationRepository.createOidcNonce() }
    }

    fun consumeOidcNonce() = mutableUiState.update { it.copy(oidcNonce = null) }

    fun completeOidcAuthorization(idToken: String) = submit(context.getString(R.string.oidc_pkce_action)) {
        authenticationRepository.signInWithOidc(OidcSignInRequest(idToken))
    }

    fun oidcAuthorizationFailed() = failed(
        context.getString(R.string.oidc_pkce_action),
        context.getString(R.string.oidc_authorization_failed),
    )

    fun clearOperationError() = mutableUiState.update { it.copy(operationFailed = false, operationErrorMessage = null) }

    private fun <T : IdentityApiResult> submit(
        label: String,
        onResult: (T) -> Unit = {},
        operation: suspend () -> T,
    ) {
        viewModelScope.launch {
            if (uiState.value.isLoading) return@launch
            mutableUiState.update { it.copy(isLoading = true, loadingOperation = label, operationFailed = false, operationErrorMessage = null) }
            try {
                val result = operation()
                when (result) {
                    is SessionResponse -> {
                        sessionManager.acceptSession(result, uiState.value.tokenStorage)
                        mutableUiState.update { it.copy(tokenExpiresInSeconds = result.expiresInSeconds, mfaEnabled = result.mfaEnabled) }
                        result.demoCode?.let { code -> mutableUiState.update { it.copy(demoCode = code) } }
                        if (result.authenticated) scheduleProactiveRefresh(result.expiresInSeconds)
                    }
                    is OperationResponse -> {
                        result.mfaEnabled?.let { enabled -> mutableUiState.update { it.copy(mfaEnabled = enabled) } }
                        result.sessionStatus?.let { status ->
                            sessionManager.endSession(status, result.message)
                            proactiveRefresh?.cancel()
                            mutableUiState.update { it.copy(mfaEnabled = false) }
                        }
                        result.demoCode?.let { code -> mutableUiState.update { it.copy(demoCode = code) } }
                    }
                    is CodeResponse -> result.demoCode?.let { code -> mutableUiState.update { it.copy(demoCode = code) } }
                    is ProfileResponse -> mutableUiState.update { it.copy(profile = result.profile) }
                    is CapabilitiesResponse -> mutableUiState.update { it.copy(features = result.capabilities) }
                    is PasskeyOptionsResponse, is NonceResponse -> Unit
                }
                onResult(result)
                mutableUiState.update { it.copy(message = result.message) }
                event(context.getString(
                    R.string.operation_completed,
                    label,
                    context.getString(if (result.simulated) R.string.simulated_lowercase else R.string.real_lowercase),
                ))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: PasskeyUserCancelledException) {
                mutableUiState.update { it.copy(message = context.getString(R.string.passkey_request_cancelled)) }
                event(context.getString(R.string.passkey_request_cancelled))
            } catch (_: PasskeyUnavailableException) {
                failed(label, context.getString(R.string.no_passkey_available_for_this_app))
            } catch (_: PasskeyProviderException) {
                failed(label, context.getString(R.string.passkey_provider_unavailable))
            } catch (error: ApiResponseException) {
                failed(label, error.message)
            } catch (_: Exception) {
                failed(label)
            } finally {
                mutableUiState.update { it.copy(isLoading = false, loadingOperation = null) }
            }
        }
    }

    private fun scheduleProactiveRefresh(expiresInSeconds: Long?) {
        if (uiState.value.refreshStrategy != RefreshStrategy.PROACTIVE) return
        val delaySeconds = expiresInSeconds ?: return
        proactiveRefresh?.cancel()
        proactiveRefresh = viewModelScope.launch {
            delay((delaySeconds - 30).coerceAtLeast(1) * 1_000)
            try {
                val refreshed = refreshSessionTokens()
                mutableUiState.update { it.copy(tokenExpiresInSeconds = refreshed.expiresInSeconds) }
                mutableUiState.update { it.copy(message = refreshed.message) }
                event(context.getString(R.string.session_refresh_completed))
                scheduleProactiveRefresh(refreshed.expiresInSeconds)
            } catch (cancellation: CancellationException) { throw cancellation }
            catch (_: Exception) { failed(context.getString(R.string.session_refresh_action)) }
        }
    }

    private suspend fun restoreSession() {
        val stored = try { tokenStorage.restore() } catch (_: Exception) {
            failed(context.getString(R.string.session_status_action), context.getString(R.string.stored_credentials_unavailable))
            return
        } ?: return
        try {
            val current = sessionRepository.getSession()
            val restored = if (current.sessionStatus == "anonymous") {
                refreshSessionTokens()
            } else current
            sessionManager.acceptSession(restored.copy(accessToken = null, refreshToken = null), stored.mode)
            mutableUiState.update { it.copy(tokenExpiresInSeconds = restored.expiresInSeconds, mfaEnabled = restored.mfaEnabled) }
            restored.expiresInSeconds?.let(::scheduleProactiveRefresh)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: ApiResponseException) {
            if (error.statusCode == 401) {
                sessionManager.clear()
                mutableUiState.update { it.copy(mfaEnabled = false) }
            }
            else failed(context.getString(R.string.session_status_action), error.message)
        } catch (_: Exception) {
            failed(context.getString(R.string.session_status_action))
        }
    }

    private suspend fun refreshSessionTokens(): SessionResponse {
        return refreshMutex.withLock {
            try {
                sessionRepository.refreshSession(RefreshSessionRequest(uiState.value.rotateRefreshToken)).also {
                    sessionManager.acceptSession(it, uiState.value.tokenStorage)
                    mutableUiState.update { state -> state.copy(tokenExpiresInSeconds = it.expiresInSeconds, mfaEnabled = it.mfaEnabled) }
                }
            } catch (error: ApiResponseException) {
                if (error.statusCode == 401) {
                    proactiveRefresh?.cancel()
                    sessionManager.clear()
                    mutableUiState.update { it.copy(mfaEnabled = false) }
                }
                throw error
            }
        }
    }

    private fun failed(label: String, errorMessage: String? = null) {
        Timber.w(context.getString(R.string.identity_operation_failed_log, label))
        mutableUiState.update {
            it.copy(
                operationFailed = true,
                operationErrorMessage = errorMessage,
                message = context.getString(R.string.operation_failed_message, label),
            )
        }
        event(context.getString(R.string.operation_failed_event, label))
    }

    private fun event(message: String) = mutableUiState.update { it.copy(events = (it.events + message).takeLast(30)) }

    fun clearCredentials() {
        proactiveRefresh?.cancel()
        viewModelScope.launch {
            sessionManager.clear()
            mutableUiState.update { it.copy(mfaEnabled = false) }
            event(context.getString(R.string.local_credentials_cleared))
        }
    }
}
