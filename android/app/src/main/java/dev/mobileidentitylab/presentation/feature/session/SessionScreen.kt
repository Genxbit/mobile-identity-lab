package dev.mobileidentitylab.presentation.feature.session

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.feature.identity.IdentityOperation
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.feature.identity.needsVerification
import dev.mobileidentitylab.presentation.feature.session.components.SessionExperiments
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.IdentityTab
import dev.mobileidentitylab.presentation.navigation.activityViewModel
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun SessionScreen(
    chrome: DestinationChrome,
    onStartDemo: (SessionSnapshot) -> Unit,
    onOpenProfile: () -> Unit,
    viewModel: SessionViewModel = hiltViewModel(),
    identity: IdentityViewModel = activityViewModel(),
) {
    val state by identity.uiState.collectAsStateWithLifecycle()
    val preferences by viewModel.uiState.collectAsStateWithLifecycle()
    val busy = state.isLoading || preferences.saving

    AppScaffold(chrome, tab = IdentityTab.Session, busy = busy) { modifier ->
        SessionContent(
            session = state.session,
            loadingOperation = state.loadingOperation,
            onRefreshSession = identity::refreshSession,
            onLogout = identity::logout,
            busy = busy,
            onStartDemo = { onStartDemo(state.session) },
            onOpenProfile = onOpenProfile,
            modifier = modifier,
        ) {
            SessionExperiments(
                refreshStrategy = state.refreshStrategy,
                storage = preferences.storage,
                rotateRefreshToken = state.rotateRefreshToken,
                onSelectStorage = viewModel::selectStorage,
                onSelectRefreshStrategy = identity::selectRefreshStrategy,
                onSetRotateRefreshToken = identity::setRotateRefreshToken,
                onExpireSession = identity::expireSession,
                onRevokeSession = identity::revokeSession,
                onClearCredentials = identity::clearCredentials,
                enabled = !busy,
            )
        }
    }
    if (preferences.error != null) {
        IdentityErrorDialog(message = preferences.error, onClose = viewModel::clearError)
    } else {
        IdentityErrorDialog(state.operationError, onClose = identity::clearOperationError)
    }
}

@Composable
private fun SessionContent(
    session: SessionSnapshot,
    loadingOperation: IdentityOperation?,
    onRefreshSession: () -> Unit,
    onLogout: () -> Unit,
    busy: Boolean,
    onStartDemo: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    experiments: @Composable () -> Unit = {},
) {
    Column(modifier) {
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            loadingOperation?.let {
                Text(stringResource(it.label), Modifier.padding(horizontal = 24.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
        DemoPageLayout(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.session),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )

            if (session.canOpenProfile) {
                ListItem(
                    overlineContent = { Text(stringResource(R.string.simulated_session)) },
                    headlineContent = { Text(stringResource(R.string.demo_account)) },
                    supportingContent = {
                        Text(session.userId.orEmpty().ifBlank { stringResource(R.string.test_email_placeholder) })
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenProfile, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.open_protected_profile))
                    }
                    OutlinedButton(onClick = onRefreshSession, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.refresh_session))
                    }
                    OutlinedButton(onClick = onLogout, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sign_out))
                    }
                }
                experiments()
            } else {
                val notice = when {
                    session.needsVerification -> SessionNotice.Verification
                    session.status == "expired" -> SessionNotice.Expired
                    session.status == "revoked" -> SessionNotice.Revoked
                    else -> SessionNotice.SignedOut
                }
                InactiveSessionCard(notice, busy, onStartDemo, onRefreshSession)
            }
        }
    }
}

private enum class SessionNotice(
    @StringRes val title: Int,
    @StringRes val description: Int,
    @StringRes val signInLabel: Int,
) {
    SignedOut(R.string.you_re_signed_out, R.string.start_a_demo_to_explore_a_simulated_session, R.string.start_a_demo),
    Verification(R.string.verification_needed, R.string.finish_the_demo_verification_step_to_open_your_profile, R.string.continue_verification),
    Expired(R.string.session_expired, R.string.sign_in_to_start_a_new_demo_session, R.string.sign_in_again),
    Revoked(R.string.session_ended, R.string.this_demo_session_was_revoked, R.string.sign_in_again),
}

@Composable
private fun InactiveSessionCard(
    notice: SessionNotice,
    busy: Boolean,
    onStartDemo: () -> Unit,
    onRefreshSession: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(notice.title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(notice.description), style = MaterialTheme.typography.bodyMedium)
            if (notice == SessionNotice.Expired) {
                Button(onClick = onRefreshSession, enabled = !busy) {
                    Text(stringResource(R.string.refresh_session))
                }
            }
            val label = stringResource(notice.signInLabel)
            if (notice == SessionNotice.Expired || notice == SessionNotice.Revoked) {
                OutlinedButton(onClick = onStartDemo, enabled = !busy) { Text(label) }
            } else {
                Button(onClick = onStartDemo, enabled = !busy) { Text(label) }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ExpiredSessionPreview() = IdentityLabTheme {
    SessionContent(
        session = SessionSnapshot(status = "expired"),
        loadingOperation = null,
        onRefreshSession = {},
        onLogout = {},
        busy = false,
        onStartDemo = {},
        onOpenProfile = {},
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ActiveSessionPreview() = IdentityLabTheme {
    SessionContent(
        session = SessionSnapshot(status = "authenticated", authenticated = true, userId = "learner@example.test"),
        loadingOperation = null,
        onRefreshSession = {},
        onLogout = {},
        busy = false,
        onStartDemo = {},
        onOpenProfile = {},
    )
}
