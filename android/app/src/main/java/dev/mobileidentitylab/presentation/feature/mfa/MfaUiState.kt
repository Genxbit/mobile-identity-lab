package dev.mobileidentitylab.presentation.feature.mfa

import dev.mobileidentitylab.presentation.components.UiText

internal data class MfaUiState(
    val signedIn: Boolean = false,
    val enabled: Boolean = false,
    val setupSecret: String? = null,
    val provisioningUri: String? = null,
    val busy: Boolean = false,
    val error: UiText? = null,
)
