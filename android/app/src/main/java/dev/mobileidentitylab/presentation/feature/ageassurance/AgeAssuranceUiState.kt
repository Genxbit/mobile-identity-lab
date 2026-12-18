package dev.mobileidentitylab.presentation.feature.ageassurance

import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.UiText

internal enum class AgeScenario(val wireValue: String, val label: Int) {
    Under13("under-13", R.string.under_13),
    Ages13To15("13-15", R.string.text_13_15),
    Ages16To17("16-17", R.string.text_16_17),
    Adult("18-plus", R.string.age_18_plus),
    Unknown("unknown", R.string.unknown),
}

internal data class AgeAssuranceUiState(
    val scenario: AgeScenario = AgeScenario.Ages16To17,
    val running: Boolean = false,
    val error: UiText? = null,
    val resultMessage: String? = null,
)
