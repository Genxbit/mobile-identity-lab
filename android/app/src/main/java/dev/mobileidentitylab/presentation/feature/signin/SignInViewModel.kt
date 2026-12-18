package dev.mobileidentitylab.presentation.feature.signin

import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.mobileidentitylab.R
import dev.mobileidentitylab.data.auth.PasskeyProviderException
import dev.mobileidentitylab.data.auth.PasskeyUnavailableException
import dev.mobileidentitylab.data.auth.PasskeyUserCancelledException
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.usecase.EmailAuthAction
import dev.mobileidentitylab.domain.usecase.SignInUseCase
import dev.mobileidentitylab.presentation.components.UiText
import dev.mobileidentitylab.presentation.components.toOperationError
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class SignInViewModel(
    private val signIn: SignInUseCase,
    method: AuthenticationMethod = AuthenticationMethod.EMAIL_PASSWORD,
    configured: Boolean = method.configured,
) : ViewModel() {
    @Inject constructor(
        signIn: SignInUseCase,
        savedStateHandle: SavedStateHandle,
    ) : this(signIn, savedStateHandle.toRoute<SignInRoute>().method)

    private val mutableUiState = MutableStateFlow(SignInUiState(method = method, configured = configured))
    val uiState = mutableUiState.asStateFlow()

    fun editEmail(email: String) {
        mutableUiState.update { it.copy(email = email) }
    }

    fun signInWithEmail(password: String) = authenticateEmail(EmailAuthAction.SignIn, password)

    fun register(password: String) = authenticateEmail(EmailAuthAction.Register, password)

    private fun authenticateEmail(action: EmailAuthAction, password: String) {
        val email = uiState.value.email
        val loadingAction = when (action) {
            EmailAuthAction.SignIn -> SignInAction.SignIn
            EmailAuthAction.Register -> SignInAction.Register
        }
        runAction(loadingAction) {
            if (!signIn.authenticateEmail(action, email, password)) {
                mutableUiState.update { it.copy(showRequiredFields = true) }
            }
        }
    }

    fun startProviderSignIn(activity: Activity) {
        val method = uiState.value.method
        if (method == AuthenticationMethod.EMAIL_PASSWORD) return
        if (!uiState.value.configured) return

        runAction(SignInAction.ProviderSignIn) {
            if (method == AuthenticationMethod.OIDC_PKCE) {
                val nonce = signIn.createOidcNonce()
                mutableUiState.update { it.copy(pendingOidcNonce = nonce) }
            } else {
                signIn.signInWithProvider(method, activity)
            }
        }
    }

    fun onOidcLaunchStarted() = mutableUiState.update { it.copy(pendingOidcNonce = null) }

    fun completeOidcAuthorization(idToken: String) = runAction(SignInAction.ProviderSignIn) {
        signIn.signInWithOidc(idToken)
    }

    fun oidcAuthorizationFailed() = fail(UiText.Resource(R.string.oidc_authorization_failed))

    fun clearError() = mutableUiState.update { it.copy(error = null) }

    private fun runAction(action: SignInAction, request: suspend () -> Unit) {
        if (uiState.value.loadingAction != null) return
        mutableUiState.update {
            it.copy(loadingAction = action, showRequiredFields = false, error = null)
        }
        viewModelScope.launch {
            try {
                request()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: PasskeyUserCancelledException) {
                // The user closed the credential picker.
            } catch (_: PasskeyUnavailableException) {
                fail(UiText.Resource(R.string.no_passkey_available_for_this_app))
            } catch (_: PasskeyProviderException) {
                fail(UiText.Resource(R.string.passkey_provider_unavailable))
            } catch (error: Exception) {
                fail(error.toOperationError())
            } finally {
                mutableUiState.update { it.copy(loadingAction = null) }
            }
        }
    }

    private fun fail(message: UiText) {
        mutableUiState.update { it.copy(error = message) }
    }
}
