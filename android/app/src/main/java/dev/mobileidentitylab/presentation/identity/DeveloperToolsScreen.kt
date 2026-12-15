package dev.mobileidentitylab.presentation.identity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun DeveloperToolsScreen(
    panel: DeveloperToolPanel,
    state: IdentityUiState,
    actions: IdentityScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    var backendUrl by rememberSaveable(state.backendUrl) { mutableStateOf(state.backendUrl) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(panel.titleRes), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.development_controls_for_the_simulated_identity_demo))
        when (panel) {
            DeveloperToolPanel.Backend -> {
                OutlinedTextField(
                    value = backendUrl,
                    onValueChange = { backendUrl = it },
                    label = { Text(stringResource(R.string.backend_base_url)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { actions.configureBackendUrl(backendUrl) }) { Text(stringResource(R.string.save_url)) }
                    Button(onClick = actions.checkBackend, enabled = !state.isLoading) {
                        if (state.loadingOperation == stringResource(R.string.check_health)) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else Text(stringResource(R.string.check_health))
                    }
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.backendMessage, style = MaterialTheme.typography.titleMedium)
                        Text(state.backendUrl, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            DeveloperToolPanel.Capabilities -> {
                Button(onClick = actions.loadCapabilities, enabled = !state.isLoading) {
                    if (state.loadingOperation == stringResource(R.string.lab_capabilities_action)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else Text(stringResource(R.string.refresh_feature_status))
                }
                state.features.forEach { (feature, status) ->
                    Text(stringResource(R.string.feature_status_value,
                        feature.replace('_', ' ').replaceFirstChar(Char::uppercase), status.replace('-', ' ')))
                }
            }
            DeveloperToolPanel.Activity -> {
                Text(state.message, style = MaterialTheme.typography.titleMedium)
                state.demoCode?.let { code -> Text(stringResource(R.string.demo_only_code, code)) }
                state.events.asReversed().forEach { Text(stringResource(R.string.event_log_entry, it), style = MaterialTheme.typography.bodySmall) }
            }
            DeveloperToolPanel.Reset -> {
                Text(stringResource(R.string.clear_demo_accounts_and_sessions_on_the_local_backend))
                Button(onClick = { confirmReset = true }, enabled = !state.isLoading) {
                    if (state.loadingOperation == stringResource(R.string.lab_reset_action)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else Text(stringResource(R.string.reset_demo))
                }
                if (confirmReset) {
                    AlertDialog(
                        onDismissRequest = { confirmReset = false },
                        title = { Text(stringResource(R.string.reset_this_demo)) },
                        text = { Text(stringResource(R.string.this_clears_the_demo_accounts_and_sessions_on_the_local_back)) },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmReset = false
                                actions.resetLab()
                            }) { Text(stringResource(R.string.reset_demo)) }
                        },
                        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DeveloperToolsPreview() {
    IdentityLabTheme { DeveloperToolsScreen(DeveloperToolPanel.Backend, IdentityUiState(), IdentityScreenCallbacks()) }
}
