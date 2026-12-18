package dev.mobileidentitylab.presentation.feature.recovery

import dev.mobileidentitylab.presentation.components.UiText

internal enum class RecoveryOperation { RequestCode, Confirm }

internal data class RecoveryUiState(
    val requestedEmail: String? = null,
    val demoCode: String? = null,
    val completionMessage: String? = null,
    val operation: RecoveryOperation? = null,
    val error: UiText? = null,
) {
    val busy: Boolean get() = operation != null
}
