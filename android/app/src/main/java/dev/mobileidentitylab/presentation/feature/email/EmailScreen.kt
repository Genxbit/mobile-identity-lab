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
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyField
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun EmailDetailsScreen(
    chrome: DestinationChrome,
    viewModel: EmailManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.completionMessage != null) {
        LaunchedEffect(Unit) { chrome.onBack() }
        return
    }

    AppScaffold(chrome, busy = state.busy) { modifier ->
        EmailDetailsContent(
            state = state,
            onEditEmail = viewModel::editEmail,
            onRequestCode = viewModel::requestEmailChange,
            onSubmitCode = viewModel::confirmEmailChange,
            modifier = modifier,
        )
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun EmailDetailsContent(
    state: EmailManagementUiState,
    onEditEmail: (String) -> Unit,
    onRequestCode: () -> Unit,
    onSubmitCode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier) {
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
            JourneyHeading(stringResource(R.string.manage_your_email))
            Text(
                stringResource(if (state.signedIn) R.string.email_change_description else R.string.email_change_sign_in),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        if (state.prompt == null) {
            JourneyField(
                value = state.newEmail,
                onValueChange = onEditEmail,
                label = stringResource(R.string.new_test_email),
                enabled = state.signedIn && !state.busy,
                keyboardType = KeyboardType.Email,
            )
            DemoButton(
                label = stringResource(R.string.request_email_change),
                enabled = !state.busy && state.signedIn && state.newEmail.isNotBlank(),
                onClick = onRequestCode,
                loading = state.busy,
            )
        }
        state.prompt?.let { prompt ->
            var code by remember { mutableStateOf("") }
            CenterNote(stringResource(R.string.simulated_verification_code))
            prompt.demoCode?.let { DemoCodeCard(it) }
            CodeEntry(
                code, { code = it }, R.string.confirm_email_change, state.busy, onSubmitCode,
                canSubmit = code.length == 6,
                loading = state.verifying,
            )
        }
        CenterNote(stringResource(R.string.email_change_simulation))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ManageEmailScreenPreview() = IdentityLabTheme {
    EmailDetailsContent(EmailManagementUiState(signedIn = true), {}, {}, {})
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ChangeEmailScreenPreview() = IdentityLabTheme {
    EmailDetailsContent(
        state = EmailManagementUiState(signedIn = true, prompt = EmailCodePrompt(demoCode = "123456")),
        onEditEmail = {},
        onRequestCode = {},
        onSubmitCode = {},
    )
}
