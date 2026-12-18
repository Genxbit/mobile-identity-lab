package dev.mobileidentitylab.presentation.feature.session.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.presentation.components.ChoiceMenu
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionExperiments(
    refreshStrategy: RefreshStrategy,
    storage: TokenStorageMode,
    rotateRefreshToken: Boolean,
    onSelectStorage: (TokenStorageMode) -> Unit,
    onSelectRefreshStrategy: (RefreshStrategy) -> Unit,
    onSetRotateRefreshToken: (Boolean) -> Unit,
    onExpireSession: () -> Unit,
    onRevokeSession: () -> Unit,
    onClearCredentials: () -> Unit,
    enabled: Boolean,
    initiallyExpanded: Boolean = false,
    labControlsAvailable: Boolean? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val expansionState = stringResource(if (expanded) R.string.session_experiments_expanded else R.string.session_experiments_collapsed)

    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surfaceBright) {
        Column {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).semantics { stateDescription = expansionState },
            ) {
                Icon(painterResource(R.drawable.ic_demo_flask), null)
                Text(
                    stringResource(R.string.session_experiments),
                    Modifier.weight(1f).padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            }
            if (expanded) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChoiceMenu(
                        R.string.refresh_strategy, refreshStrategy, RefreshStrategy.entries, enabled, onSelectRefreshStrategy,
                    ) { it.label() }
                    ChoiceMenu(
                        R.string.token_storage, storage, TokenStorageMode.entries, enabled, onSelectStorage,
                        supportingText = { Text(stringResource(R.string.storage_applies_next_sign_in)) },
                    ) { it.label() }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                            value = rotateRefreshToken,
                            enabled = enabled,
                            role = Role.Switch,
                            onValueChange = onSetRotateRefreshToken,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.rotate_refresh_token), Modifier.weight(1f))
                        Switch(
                            checked = rotateRefreshToken, onCheckedChange = null, enabled = enabled,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.tertiary),
                        )
                    }
                    HorizontalDivider()
                    TextButton(onClick = onClearCredentials, enabled = enabled) {
                        Text(stringResource(R.string.clear_credentials))
                    }
                    when (labControlsAvailable) {
                        true -> {
                            TextButton(onClick = onExpireSession, enabled = enabled) {
                                Text(stringResource(R.string.expire_demo_session))
                            }
                            TextButton(onClick = onRevokeSession, enabled = enabled) {
                                Text(stringResource(R.string.revoke_demo_session), color = colors.error)
                            }
                        }
                        false -> Text(
                            stringResource(R.string.lab_controls_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        null -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun RefreshStrategy.label() = stringResource(when (this) {
    RefreshStrategy.MANUAL -> R.string.manual
    RefreshStrategy.REACTIVE -> R.string.reactive
    RefreshStrategy.PROACTIVE -> R.string.proactive
})

@Composable
private fun TokenStorageMode.label() = stringResource(when (this) {
    TokenStorageMode.IN_MEMORY -> R.string.in_memory
    TokenStorageMode.DATASTORE -> R.string.datastore
    TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE -> R.string.keystore_encrypted_datastore
})

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SessionExperimentsPreview() = IdentityLabTheme {
    SessionExperiments(
        refreshStrategy = RefreshStrategy.MANUAL,
        storage = TokenStorageMode.IN_MEMORY,
        rotateRefreshToken = true,
        onSelectStorage = {},
        onSelectRefreshStrategy = {},
        onSetRotateRefreshToken = {},
        onExpireSession = {},
        onRevokeSession = {},
        onClearCredentials = {},
        enabled = true,
        initiallyExpanded = true,
        labControlsAvailable = false,
    )
}
