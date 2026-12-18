package dev.mobileidentitylab.presentation.feature.profile

import dev.mobileidentitylab.data.remote.dto.ProfileResponse
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.components.UiText

internal data class ProfileUiState(
    val session: SessionSnapshot = SessionSnapshot(),
    val details: ProfileResponse? = null,
    val loading: Boolean = false,
    val error: UiText? = null,
)
