package dev.mobileidentitylab.presentation.feature.email

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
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
import dev.mobileidentitylab.presentation.components.DestinationCard
import dev.mobileidentitylab.presentation.components.FeatureHero
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyBody
import dev.mobileidentitylab.presentation.components.JourneyField
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun ManageEmailScreen(
    chrome: DestinationChrome,
    onVerifyEmail: () -> Unit,
    onChangeEmail: () -> Unit,
) {
    AppScaffold(chrome, showsSimulationLabel = true) { modifier ->
        ManageEmailContent(
            onVerifyEmail = onVerifyEmail,
            onChangeEmail = onChangeEmail,
            modifier = modifier,
        )
    }
}

@Composable
private fun ManageEmailContent(
    onVerifyEmail: () -> Unit,
    onChangeEmail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier) {
        JourneyHeading(stringResource(R.string.manage_your_email))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DestinationCard(stringResource(R.string.verify_demo_email), R.drawable.ic_demo_mail_check, onClick = onVerifyEmail)
            DestinationCard(stringResource(R.string.change_demo_email), R.drawable.ic_demo_mail_edit, onClick = onChangeEmail)
        }
        CenterNote(stringResource(R.string.no_email_will_be_sent))
    }
}

internal enum class EmailMode(val title: Int, val submitLabel: Int) {
    Verify(R.string.verify_demo_email, R.string.verify_email),
    Change(R.string.change_demo_email, R.string.confirm_email_change),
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

    AppScaffold(chrome, busy = state.busy, showsSimulationLabel = true, onBack = onBack) { modifier ->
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
        JourneyHeading(stringResource(mode.title))
        if (changingEmail) {
            JourneyField(
                value = state.newEmail,
                onValueChange = onEditEmail,
                label = stringResource(R.string.new_test_email),
                placeholder = stringResource(R.string.new_email_placeholder),
                enabled = !state.busy,
                keyboardType = KeyboardType.Email,
                leadingIcon = R.drawable.ic_demo_mail,
            )
        } else {
            FeatureHero(R.drawable.ic_demo_mail, stringResource(R.string.confirm_your_demo_email_address))
        }

        if (changingEmail || state.prompt == null) {
            DemoButton(
                label = stringResource(if (changingEmail) R.string.request_email_change else R.string.start_demo_email_verification),
                enabled = !state.busy && (!changingEmail || state.newEmail.isNotBlank()),
                onClick = onRequestCode,
                loading = if (changingEmail) state.operation == EmailOperation.RequestChange else state.verifying,
            )
        }
        state.prompt?.let { prompt ->
            var code by remember { mutableStateOf("") }
            if (changingEmail) JourneyBody(stringResource(R.string.confirm_the_change_with_the_demo_code))
            prompt.demoCode?.let { DemoCodeCard(it) }
            CodeEntry(code, { code = it }, mode.submitLabel, state.busy, onSubmitCode, loading = state.verifying)
        }
        state.completionMessage?.let { JourneyBody(it) }
        CenterNote(stringResource(R.string.no_email_will_be_sent))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ManageEmailScreenPreview() = IdentityLabTheme {
    ManageEmailContent(onVerifyEmail = {}, onChangeEmail = {})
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
        state = EmailManagementUiState(prompt = EmailCodePrompt(demoCode = "123456")),
        onEditEmail = {},
        onRequestCode = {},
        onSubmitCode = {},
    )
}
