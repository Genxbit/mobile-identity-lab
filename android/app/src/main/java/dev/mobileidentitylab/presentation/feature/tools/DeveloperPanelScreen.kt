package dev.mobileidentitylab.presentation.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.feature.identity.IdentityOperation
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.tools.components.BackendConnectionPanel
import dev.mobileidentitylab.presentation.feature.tools.components.DeveloperPanelLayout
import dev.mobileidentitylab.presentation.feature.tools.components.FeatureStatusPanel
import dev.mobileidentitylab.presentation.feature.tools.components.ResetDemoPanel
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.activityViewModel

@Composable
internal fun DeveloperPanelScreen(
    chrome: DestinationChrome,
    panel: DeveloperToolPanel,
    viewModel: DeveloperToolsViewModel = activityViewModel(),
    identity: IdentityViewModel = activityViewModel(),
) {
    val tools by viewModel.uiState.collectAsStateWithLifecycle()
    val state by identity.uiState.collectAsStateWithLifecycle()
    val busy = when (panel) {
        DeveloperToolPanel.Backend -> state.isLoading || tools.operation != null
        DeveloperToolPanel.Capabilities -> tools.operation != null
        DeveloperToolPanel.Reset -> state.isLoading
    }

    AppScaffold(chrome, busy = busy) { modifier ->
        DeveloperPanelLayout(panel, modifier) {
            when (panel) {
                DeveloperToolPanel.Backend -> BackendConnectionPanel(
                    backendUrl = state.backendUrl,
                    backendMessage = when (val status = tools.backendStatus.takeIf { tools.checkedUrl == state.backendUrl }) {
                        is BackendConnectionStatus.Available -> stringResource(R.string.available_http, status.httpCode)
                        is BackendConnectionStatus.Unavailable -> stringResource(R.string.backend_unavailable)
                        null -> stringResource(R.string.not_checked_yet)
                    },
                    busy = busy,
                    checking = tools.operation == DeveloperToolsOperation.CheckBackend,
                    onSave = identity::configureBackendUrl,
                    onCheck = viewModel::checkBackend,
                )
                DeveloperToolPanel.Capabilities -> FeatureStatusPanel(
                    features = tools.features,
                    busy = busy,
                    loading = tools.operation == DeveloperToolsOperation.LoadCapabilities,
                    onRefresh = viewModel::loadCapabilities,
                )
                DeveloperToolPanel.Reset -> ResetDemoPanel(
                    busy = busy,
                    loading = state.loadingOperation == IdentityOperation.Reset,
                    onReset = identity::resetLab,
                )
            }
        }
    }

    if (panel != DeveloperToolPanel.Reset && tools.error != null) {
        IdentityErrorDialog(message = tools.error, onClose = viewModel::clearError)
    } else if (panel != DeveloperToolPanel.Capabilities) {
        IdentityErrorDialog(state.operationError, onClose = identity::clearOperationError)
    }
}
