package dev.mobileidentitylab.presentation.feature.passkey

import dev.mobileidentitylab.presentation.components.UiText

internal data class PasskeySetupUiState(
    val userId: String? = null,
    val signedIn: Boolean = false,
    val registered: Boolean = false,
    val registering: Boolean = false,
    val error: UiText? = null,
)
