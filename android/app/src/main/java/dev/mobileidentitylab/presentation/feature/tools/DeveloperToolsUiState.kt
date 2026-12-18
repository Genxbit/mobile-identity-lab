package dev.mobileidentitylab.presentation.feature.tools

import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.presentation.components.UiText

internal enum class DeveloperToolsOperation { CheckBackend, LoadCapabilities }

internal data class DeveloperToolsUiState(
    val generation: Long = 0,
    val checkedUrl: String? = null,
    val backendStatus: BackendConnectionStatus? = null,
    val features: Map<String, String> = emptyMap(),
    val operation: DeveloperToolsOperation? = null,
    val error: UiText? = null,
)
