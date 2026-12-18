package dev.mobileidentitylab.presentation.feature.email

import dev.mobileidentitylab.presentation.components.UiText

internal data class EmailCodePrompt(val demoCode: String?)
internal enum class EmailOperation { RequestVerification, RequestChange, Confirm }

internal data class EmailManagementUiState(
    val signedIn: Boolean = false,
    val newEmail: String = "",
    val prompt: EmailCodePrompt? = null,
    val operation: EmailOperation? = null,
    val error: UiText? = null,
    val completionMessage: String? = null,
) {
    val busy: Boolean get() = operation != null
    val verifying: Boolean get() = operation == EmailOperation.RequestVerification || operation == EmailOperation.Confirm
}
