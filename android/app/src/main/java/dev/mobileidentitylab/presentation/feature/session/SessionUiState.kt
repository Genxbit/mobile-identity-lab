package dev.mobileidentitylab.presentation.feature.session

import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.presentation.components.UiText

internal data class SessionPreferencesUiState(
    val storage: TokenStorageMode = TokenStorageMode.IN_MEMORY,
    val labControlsAvailable: Boolean? = null,
    val saving: Boolean = false,
    val error: UiText? = null,
)
