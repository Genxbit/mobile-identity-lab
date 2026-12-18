package dev.mobileidentitylab.presentation.feature.signin

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import dev.mobileidentitylab.presentation.components.JourneyHero
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.activityViewModel
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun SignedInScreen(
    chrome: DestinationChrome,
    onLeave: () -> Unit,
    onOpenProfile: () -> Unit,
    onStartDemo: (SessionSnapshot) -> Unit,
    viewModel: IdentityViewModel = activityViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val signedIn = state.session.canOpenProfile

    AppScaffold(
        chrome = chrome,
        busy = state.isLoading,
        showsSimulationLabel = signedIn,
        onBack = onLeave,
    ) { modifier ->
        SignedInContent(
            signedIn = signedIn,
            busy = state.isLoading,
            onOpenProfile = onOpenProfile,
            onSignIn = { onStartDemo(state.session) },
            modifier = modifier,
        )
    }
    IdentityErrorDialog(state.operationError, onClose = viewModel::clearOperationError)
}

@Composable
private fun SignedInContent(
    signedIn: Boolean,
    busy: Boolean,
    onOpenProfile: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier, journeySpacing = signedIn) {
        if (signedIn) {
            JourneyHero(
                stringResource(R.string.you_re_signed_in),
                signedIn = true,
                modifier = Modifier.padding(top = 32.dp),
            )
            DemoButton(
                stringResource(R.string.open_protected_profile), !busy, onOpenProfile,
                modifier = Modifier.padding(top = 78.dp),
            )
        } else {
            DemoButton(stringResource(R.string.sign_in_again), !busy, onSignIn)
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SignedInScreenPreview() = IdentityLabTheme {
    SignedInContent(signedIn = true, busy = false, onOpenProfile = {}, onSignIn = {})
}
