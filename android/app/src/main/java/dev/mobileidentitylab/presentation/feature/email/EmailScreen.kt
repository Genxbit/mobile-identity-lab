package dev.mobileidentitylab.presentation.feature.email

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.CenterNote
import dev.mobileidentitylab.presentation.components.CodeEntry
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoCodeCard
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.FeatureHero
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyBody
import dev.mobileidentitylab.presentation.components.JourneyField
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

internal enum class EmailMode(val title: Int, val submitLabel: Int) {
    Verify(R.string.verify_demo_email, R.string.verify_email),
    Change(R.string.manage_your_email, R.string.confirm_email_change),
}

@Composable
internal fun EmailDetailsScreen(
    chrome: DestinationChrome,
    mode: EmailMode,
    onBack: (() -> Unit)? = null,
    viewModel: EmailManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val changingEmail = mode == EmailMode.Change

    if (changingEmail && state.completionMessage != null) {
        LaunchedEffect(Unit) { chrome.onBack() }
        return
    }

    AppScaffold(chrome, busy = state.busy, showsSimulationLabel = !changingEmail, onBack = onBack) { modifier ->
        EmailDetailsContent(
            mode = mode,
            state = state,
            onEditEmail = viewModel::editEmail,
            onRequestCode = if (changingEmail) viewModel::requestEmailChange else viewModel::requestVerification,
            onSubmitCode = if (changingEmail) viewModel::confirmEmailChange else viewModel::verifyEmail,
            modifier = modifier,
        )
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun EmailDetailsContent(
    mode: EmailMode,
    state: EmailManagementUiState,
    onEditEmail: (String) -> Unit,
    onRequestCode: () -> Unit,
    onSubmitCode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val changingEmail = mode == EmailMode.Change
    DemoPageLayout(modifier) {
        if (changingEmail) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                val accent = MaterialTheme.colorScheme.primary
                Box(
                    Modifier.size(128.dp).background(accent.copy(alpha = 0.1f), RoundedCornerShape(32.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_demo_mail), null, Modifier.size(56.dp), tint = accent)
                }
                JourneyHeading(stringResource(mode.title))
                Text(
                    stringResource(if (state.signedIn) R.string.email_change_description else R.string.email_change_sign_in),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            JourneyHeading(stringResource(mode.title))
            FeatureHero(R.drawable.ic_demo_mail, stringResource(R.string.confirm_your_demo_email_address))
        }

        if (state.prompt == null) {
            if (changingEmail) {
                JourneyField(
                    value = state.newEmail,
                    onValueChange = onEditEmail,
                    label = stringResource(R.string.new_test_email),
                    enabled = state.signedIn && !state.busy,
                    keyboardType = KeyboardType.Email,
                )
            }
            DemoButton(
                label = stringResource(if (changingEmail) R.string.request_email_change else R.string.start_demo_email_verification),
                enabled = !state.busy && (!changingEmail || (state.signedIn && state.newEmail.isNotBlank())),
                onClick = onRequestCode,
                loading = state.busy,
            )
        }
        state.prompt?.let { prompt ->
            var code by remember { mutableStateOf("") }
            if (changingEmail) CenterNote(stringResource(R.string.simulated_verification_code))
            prompt.demoCode?.let { DemoCodeCard(it) }
            CodeEntry(
                code, { code = it }, mode.submitLabel, state.busy, onSubmitCode,
                canSubmit = if (changingEmail) code.length == 6 else code.isNotBlank(),
                loading = state.verifying,
            )
        }
        state.completionMessage?.let { JourneyBody(it) }
        CenterNote(stringResource(if (changingEmail) R.string.email_change_simulation else R.string.no_email_will_be_sent))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ManageEmailScreenPreview() = IdentityLabTheme {
    EmailDetailsContent(EmailMode.Change, EmailManagementUiState(signedIn = true), {}, {}, {})
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun VerifyEmailScreenPreview() = IdentityLabTheme {
    EmailDetailsContent(EmailMode.Verify, EmailManagementUiState(), onEditEmail = {}, onRequestCode = {}, onSubmitCode = {})
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ChangeEmailScreenPreview() = IdentityLabTheme {
    EmailDetailsContent(
        mode = EmailMode.Change,
        state = EmailManagementUiState(signedIn = true, prompt = EmailCodePrompt(demoCode = "123456")),
        onEditEmail = {},
        onRequestCode = {},
        onSubmitCode = {},
    )
}
