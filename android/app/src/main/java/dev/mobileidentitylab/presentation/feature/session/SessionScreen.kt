package dev.mobileidentitylab.presentation.feature.session

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoHeading
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.feature.identity.IdentityOperation
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.feature.identity.needsEmailVerification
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
            LaunchedEffect(state.backendUrl) { viewModel.checkLabControls() }
            SessionExperiments(
                labControlsAvailable = preferences.labControlsAvailable,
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
internal fun SessionContent(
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
            DemoHeading(stringResource(R.string.session))
            if (session.canOpenProfile) {
                AccountCard(session)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onOpenProfile, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.open_protected_profile))
                    }
                    FilledTonalButton(
                        onClick = onRefreshSession, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) { Text(stringResource(R.string.refresh_session)) }
                    FilledTonalButton(
                        onClick = onLogout, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) { Text(stringResource(R.string.sign_out)) }
                }
                experiments()
            } else {
                val notice = when {
                    session.needsEmailVerification -> SessionNotice.Email
                    session.needsVerification -> SessionNotice.Verification
                    session.status == "expired" -> SessionNotice.Expired
                    session.status == "revoked" -> SessionNotice.Revoked
                    else -> SessionNotice.SignedOut
                }
                InactiveSessionCard(notice, busy, onStartDemo)
            }
        }
    }
}

@Composable
private fun AccountCard(session: SessionSnapshot) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = colors.surfaceBright) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = CircleShape, color = colors.tertiaryContainer, contentColor = colors.tertiary) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_session_check), null, Modifier.size(18.dp))
                    Text(
                        stringResource(if (session.simulated) R.string.simulated_session else R.string.signed_in),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(
                    painterResource(R.drawable.ic_session_account), null,
                    Modifier.size(68.dp).background(colors.primary.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
                    tint = colors.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.demo_account), style = MaterialTheme.typography.titleMedium)
                    Text(
                        session.email?.takeIf { it.isNotBlank() }
                            ?: session.userId?.takeIf { '@' in it }
                            ?: stringResource(if (session.simulated) R.string.simulated_session else R.string.verified_test_account),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}

private enum class SessionNotice(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val description: Int,
    @StringRes val signInLabel: Int,
) {
    SignedOut(
        R.drawable.ic_status_lock, R.string.you_re_signed_out,
        R.string.start_a_demo_to_explore_a_simulated_session, R.string.start_a_demo,
    ),
    Email(
        R.drawable.ic_session_mail, R.string.verification_needed,
        R.string.verification_email_detail, R.string.continue_verification,
    ),
    Verification(
        R.drawable.ic_demo_shield, R.string.verification_needed,
        R.string.finish_the_demo_verification_step_to_open_your_profile, R.string.continue_verification,
    ),
    Expired(R.drawable.ic_demo_clock, R.string.session_expired, R.string.sign_in_again_to_continue, R.string.sign_in_again),
    Revoked(R.drawable.ic_session_hand, R.string.session_revoked, R.string.sign_in_again_to_continue, R.string.sign_in_again),
}

@Composable
private fun InactiveSessionCard(notice: SessionNotice, busy: Boolean, onStartDemo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.surfaceBright) {
        Column(
            Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                Modifier.size(150.dp, 140.dp).background(colors.primary.copy(alpha = 0.1f), RoundedCornerShape(38.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(notice.icon), null, Modifier.size(56.dp), tint = colors.primary)
            }
            Text(
                stringResource(notice.title), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            Text(
                stringResource(notice.description), style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface.copy(alpha = 0.65f), textAlign = TextAlign.Center,
            )
            DemoButton(
                stringResource(notice.signInLabel), !busy, onStartDemo,
                leadingIcon = if (notice.signInLabel == R.string.continue_verification) null else R.drawable.ic_start_demo,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SignedOutSessionPreview() = IdentityLabTheme {
    SessionContent(
        session = SessionSnapshot(),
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
        session = SessionSnapshot(status = "authenticated", authenticated = true, simulated = false, email = "learner@example.test"),
        loadingOperation = null,
        onRefreshSession = {},
        onLogout = {},
        busy = false,
        onStartDemo = {},
        onOpenProfile = {},
    )
}
