package dev.mobileidentitylab.presentation.feature.recovery

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.CenterNote
import dev.mobileidentitylab.presentation.components.CodeField
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoCodeCard
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyBody
import dev.mobileidentitylab.presentation.components.JourneyField
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.components.TestEmailField
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun RecoveryScreen(
    chrome: DestinationChrome,
    viewModel: RecoveryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(chrome, busy = state.busy, showsSimulationLabel = true) { modifier ->
        RecoveryContent(
            state = state,
            onStart = viewModel::start,
            onComplete = viewModel::complete,
            modifier = modifier,
        )
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun RecoveryContent(
    state: RecoveryUiState,
    onStart: (String) -> Unit,
    onComplete: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier) {
        val title = if (state.requestedEmail == null) R.string.recover_access else R.string.finish_account_recovery
        JourneyHeading(stringResource(title))
        when {
            state.completionMessage != null -> Text(state.completionMessage)
            state.requestedEmail == null -> RequestRecoveryCode(
                busy = state.busy,
                loading = state.operation == RecoveryOperation.RequestCode,
                onStart = onStart,
            )
            else -> ConfirmRecovery(
                demoCode = state.demoCode,
                busy = state.busy,
                loading = state.operation == RecoveryOperation.Confirm,
                onComplete = onComplete,
            )
        }
    }
}

@Composable
private fun RequestRecoveryCode(busy: Boolean, loading: Boolean, onStart: (String) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }

    TestEmailField(
        value = email,
        onValueChange = { email = it },
        enabled = !busy,
    )
    DemoButton(
        label = stringResource(R.string.start_demo_recovery),
        enabled = !busy && email.isNotBlank(),
        onClick = { onStart(email) },
        loading = loading,
    )
    CenterNote(stringResource(R.string.no_email_will_be_sent))
}

@Composable
private fun ConfirmRecovery(
    demoCode: String?,
    busy: Boolean,
    loading: Boolean,
    onComplete: (String, String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    JourneyBody(stringResource(R.string.use_the_code_shown_in_this_demo))
    demoCode?.let { DemoCodeCard(it) }
    CodeField(
        value = code,
        onValueChange = { code = it },
        enabled = !busy,
    )
    JourneyField(
        value = password,
        onValueChange = { password = it },
        label = stringResource(R.string.new_test_password),
        enabled = !busy,
        keyboardType = KeyboardType.Password,
        visualTransformation = PasswordVisualTransformation(),
        leadingIcon = R.drawable.ic_demo_lock,
    )
    CenterNote(stringResource(R.string.test_account_password_requirement))
    DemoButton(
        label = stringResource(R.string.confirm_recovery),
        enabled = !busy && code.isNotBlank() && password.isNotBlank(),
        onClick = { onComplete(code, password) },
        loading = loading,
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RecoveryScreenPreview() = IdentityLabTheme {
    RecoveryContent(
        state = RecoveryUiState(requestedEmail = "learner@example.test", demoCode = "123456"),
        onStart = {},
        onComplete = { _, _ -> },
    )
}
