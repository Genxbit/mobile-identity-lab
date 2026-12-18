package dev.mobileidentitylab.presentation.feature.home

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyBody
import dev.mobileidentitylab.presentation.components.JourneyHero
import dev.mobileidentitylab.presentation.components.SessionStatus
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
    DemoPageLayout(modifier, journeySpacing = true) {
        JourneyHero(
            stringResource(R.string.sign_in_your_way),
            signedIn = session.canOpenProfile,
            modifier = Modifier.padding(top = 32.dp),
        )
        JourneyBody(stringResource(R.string.see_how_signing_in_unlocks_a_profile), Modifier.padding(top = 16.dp))
        DemoButton(
            label = stringResource(if (session.canOpenProfile) R.string.continue_demo else R.string.start_a_demo),
            enabled = !busy,
            onClick = onStartDemo,
            modifier = Modifier.padding(top = 48.dp),
        )
        SessionStatus(session, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 28.dp))
    }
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
