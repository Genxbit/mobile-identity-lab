package dev.mobileidentitylab.presentation.feature.profile

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.data.remote.dto.ProfileResponse
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoHeading
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.InfoBanner
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.activityViewModel
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun ProtectedProfileScreen(
    chrome: DestinationChrome,
    onStartDemo: (SessionSnapshot) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
    identity: IdentityViewModel = activityViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val shared by identity.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.session.accountId, state.session.userId, state.session.canOpenProfile, shared.backendUrl) {
        viewModel.load(shared.refreshStrategy, shared.rotateRefreshToken)
    }

    AppScaffold(chrome, busy = state.loading || shared.isLoading, showsSimulationLabel = true) { modifier ->
        ProtectedProfileContent(
            state = state,
            onLoadProtectedProfile = { viewModel.load(shared.refreshStrategy, shared.rotateRefreshToken, retry = true) },
            onStartDemo = { onStartDemo(state.session) },
            modifier = modifier,
        )
    }
    val error = state.error
    if (error != null) {
        IdentityErrorDialog(message = error, onClose = viewModel::clearError)
    } else {
        IdentityErrorDialog(shared.operationError, onClose = identity::clearOperationError)
    }
}

@Composable
private fun ProtectedProfileContent(
    state: ProfileUiState,
    onLoadProtectedProfile: () -> Unit,
    onStartDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier) {
        DemoHeading(stringResource(R.string.protected_profile))
        Text(stringResource(R.string.simulated))
        val profile = state.details?.profile
        when {
            profile != null -> {
                OutlinedCard {
                    val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    ListItem(
                        overlineContent = { Text(stringResource(R.string.profile_name)) },
                        headlineContent = { Text(profile["displayName"] ?: stringResource(R.string.demo_account)) },
                        colors = colors,
                    )
                    profile["email"]?.let { email ->
                        HorizontalDivider()
                        ListItem(
                            overlineContent = { Text(stringResource(R.string.email)) },
                            headlineContent = { Text(email) },
                            colors = colors,
                        )
                    }
                }
                InfoBanner(stringResource(R.string.profile_unlocked), R.drawable.ic_demo_shield, positive = true)
            }
            state.loading -> DemoButton(
                stringResource(R.string.open_protected_profile), false, onLoadProtectedProfile, loading = true,
            )
            !state.session.canOpenProfile -> DemoButton(stringResource(R.string.sign_in_again), true, onStartDemo)
            else -> {
                DemoButton(stringResource(R.string.retry), true, onLoadProtectedProfile)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ProtectedProfileScreenPreview() = IdentityLabTheme {
    ProtectedProfileContent(
        state = ProfileUiState(
            details = ProfileResponse(profile = mapOf("displayName" to "Demo learner", "email" to "learner@example.test")),
            session = SessionSnapshot(status = "authenticated", authenticated = true),
        ),
        onLoadProtectedProfile = {},
        onStartDemo = {},
    )
}
