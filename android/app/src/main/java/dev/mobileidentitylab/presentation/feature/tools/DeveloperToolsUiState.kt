package dev.mobileidentitylab.presentation.feature.tools

import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.presentation.components.UiText

internal data class DeveloperToolsUiState(
    val generation: Long = 0,
    val checkedUrl: String? = null,
    val backendStatus: BackendConnectionStatus? = null,
    val checking: Boolean = false,
    val error: UiText? = null,
)
