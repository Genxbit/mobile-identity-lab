package dev.mobileidentitylab.presentation.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoHeading
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyHero
import dev.mobileidentitylab.presentation.components.SessionStatus
import dev.mobileidentitylab.presentation.feature.email.EmailVerificationScreen
import dev.mobileidentitylab.presentation.feature.identity.needsEmailVerification
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.IdentityTab
import dev.mobileidentitylab.presentation.navigation.activityViewModel
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun HomeScreen(
    chrome: DestinationChrome,
    onStartDemo: (SessionSnapshot) -> Unit,
    viewModel: IdentityViewModel = activityViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.session.needsEmailVerification) {
        EmailVerificationScreen(chrome, state.isLoading)
        IdentityErrorDialog(state.operationError, onClose = viewModel::clearOperationError)
        return
    }

    AppScaffold(chrome, tab = IdentityTab.Home, busy = state.isLoading) { modifier ->
        HomeContent(
            session = state.session,
            busy = state.isLoading,
            onStartDemo = { onStartDemo(state.session) },
            modifier = modifier,
        )
    }
    IdentityErrorDialog(state.operationError, onClose = viewModel::clearOperationError)
}

@Composable
private fun HomeContent(
    session: SessionSnapshot,
    busy: Boolean,
    onStartDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val signedIn = session.canOpenProfile
    DemoPageLayout(modifier, journeySpacing = true) {
        DemoHeading(stringResource(R.string.identity_lab))
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            JourneyHero(
                title = stringResource(if (signedIn) R.string.you_re_signed_in else R.string.sign_in_your_way),
                signedIn = signedIn,
                spacing = 20.dp,
            )
            if (signedIn) {
                SessionStatus(session)
            } else {
                Text(
                    stringResource(R.string.see_how_signing_in_unlocks_a_profile),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
            DemoButton(
                label = stringResource(if (signedIn) R.string.open_protected_profile else R.string.start_a_demo),
                enabled = !busy,
                onClick = onStartDemo,
                leadingIcon = if (signedIn) null else R.drawable.ic_start_demo,
            )
            if (!signedIn) SessionStatus(session)
        }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun SignedInHomePreview() = IdentityLabTheme {
    HomeContent(SessionSnapshot(authenticated = true, simulated = false), busy = false, onStartDemo = {})
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun HomeScreenPreview() = IdentityLabTheme {
    HomeContent(
        session = SessionSnapshot(),
        busy = false,
        onStartDemo = {},
    )
}
