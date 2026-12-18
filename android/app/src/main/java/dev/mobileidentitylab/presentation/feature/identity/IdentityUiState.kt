package dev.mobileidentitylab.presentation.feature.identity

import androidx.annotation.StringRes
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.components.UiText

internal data class IdentityUiState(
    val backendUrl: String = BuildConfig.API_BASE_URL,
    val loadingOperation: IdentityOperation? = null,
    val operationError: UiText? = null,
    val session: SessionSnapshot = SessionSnapshot(),
    val refreshStrategy: RefreshStrategy = RefreshStrategy.MANUAL,
    val rotateRefreshToken: Boolean = true,
) {
    val isLoading: Boolean get() = loadingOperation != null
}

internal enum class IdentityOperation(@StringRes val label: Int) {
    SaveBackend(R.string.save_url),
    Refresh(R.string.session_refresh_action),
    SignOut(R.string.logout_action),
    Expire(R.string.session_expiration_action),
    Revoke(R.string.session_revocation_action),
    Reset(R.string.lab_reset_action),
    Restore(R.string.session_status_action),
    ClearCredentials(R.string.clear_credentials),
}

internal val SessionSnapshot.needsVerification
    get() = requiresMfa || status == "mfa_pending"

internal val SessionSnapshot.needsEmailVerification
    get() = status == "email_verification_required"

internal val SessionSnapshot.canOpenProfile
    get() = authenticated && !needsVerification
