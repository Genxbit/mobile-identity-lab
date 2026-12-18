package dev.mobileidentitylab.presentation.feature.ageassurance

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.ChoiceMenu
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.InfoBanner
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun AgeAssuranceScreen(
    chrome: DestinationChrome,
    viewModel: AgeAssuranceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(chrome, busy = state.running, showsSimulationLabel = true) { modifier ->
        AgeAssuranceContent(state, viewModel::selectScenario, viewModel::runDemo, modifier)
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun AgeAssuranceContent(
    state: AgeAssuranceUiState,
    onSelectScenario: (AgeScenario) -> Unit,
    onRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier) {
        JourneyHeading(stringResource(R.string.explore_age_assurance))
        Text(stringResource(R.string.age_assurance_simulation_intro))
        ChoiceMenu(R.string.demo_signal, state.scenario, AgeScenario.entries, !state.running, onSelectScenario) {
            stringResource(it.label)
        }
        DemoButton(
            label = stringResource(R.string.run_demo),
            enabled = !state.running,
            onClick = onRun,
            loading = state.running,
        )
        state.resultMessage?.let { Text(it) }
        InfoBanner(stringResource(R.string.age_assurance_simulation_disclaimer), R.drawable.ic_demo_info)
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun AgeAssuranceScreenPreview() = IdentityLabTheme {
    AgeAssuranceContent(state = AgeAssuranceUiState(), onSelectScenario = {}, onRun = {})
}
