package dev.mobileidentitylab.presentation.feature.tools.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.feature.tools.DeveloperToolPanel
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun DeveloperPanelLayout(
    panel: DeveloperToolPanel,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    DemoPageLayout(modifier) {
        Text(stringResource(panel.titleRes), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.development_controls_for_the_simulated_identity_demo))
        content()
    }
}

@Composable
internal fun BackendConnectionPanel(
    backendUrl: String,
    backendMessage: String,
    busy: Boolean,
    checking: Boolean,
    onSave: (String) -> Unit,
    onCheck: () -> Unit,
) {
    var draftUrl by rememberSaveable(backendUrl) { mutableStateOf(backendUrl) }
    OutlinedTextField(
        value = draftUrl,
        onValueChange = { draftUrl = it },
        label = { Text(stringResource(R.string.backend_base_url)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { onSave(draftUrl) }, enabled = !busy) {
            Text(stringResource(R.string.save_url))
        }
        OutlinedButton(onClick = onCheck, enabled = !busy) {
            if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text(stringResource(R.string.check_health))
        }
    }
    ListItem(headlineContent = { Text(backendMessage) }, supportingContent = { Text(backendUrl) })
}

@Composable
internal fun FeatureStatusPanel(
    features: Map<String, String>,
    busy: Boolean,
    loading: Boolean,
    onRefresh: () -> Unit,
) {
    DemoButton(stringResource(R.string.refresh_feature_status), !busy, onRefresh, loading)
    features.forEach { (feature, status) ->
        Text(
            stringResource(
                R.string.feature_status_value,
                feature.replace('_', ' ').replaceFirstChar(Char::uppercase),
                status.replace('-', ' '),
            ),
        )
    }
}

@Composable
internal fun ResetDemoPanel(busy: Boolean, loading: Boolean, onReset: () -> Unit) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    Text(stringResource(R.string.clear_demo_accounts_and_sessions_on_the_local_backend))
    DemoButton(stringResource(R.string.reset_demo), !busy, { confirmReset = true }, loading)
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_this_demo)) },
            text = { Text(stringResource(R.string.this_clears_the_demo_accounts_and_sessions_on_the_local_back)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        onReset()
                    },
                    enabled = !busy,
                ) { Text(stringResource(R.string.reset_demo)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DeveloperToolsPreview() = IdentityLabTheme {
    DeveloperPanelLayout(DeveloperToolPanel.Backend) {
        BackendConnectionPanel(
            backendUrl = "https://10.0.2.2:8443",
            backendMessage = stringResource(R.string.not_checked_yet),
            busy = false,
            checking = false,
            onSave = {},
            onCheck = {},
        )
    }
}
