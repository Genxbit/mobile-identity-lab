package dev.mobileidentitylab.presentation.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.mobileidentitylab.R
import dev.mobileidentitylab.data.repository.ApiResponseException

internal sealed interface UiText {
    data class Plain(val value: String) : UiText
    data class Resource(@StringRes val id: Int) : UiText
}

@Composable
internal fun UiText.resolve(): String = when (this) {
    is UiText.Plain -> value
    is UiText.Resource -> stringResource(id)
}

internal val defaultOperationError = UiText.Resource(R.string.operation_failed_dialog_message)

internal fun Exception.toOperationError(): UiText =
    (this as? ApiResponseException)?.message?.let { UiText.Plain(it) } ?: defaultOperationError
