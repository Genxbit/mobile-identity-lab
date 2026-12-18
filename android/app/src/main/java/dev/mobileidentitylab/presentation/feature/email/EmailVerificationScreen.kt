package dev.mobileidentitylab.presentation.feature.email

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoHeading
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityArtwork
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.IdentityTab
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun EmailVerificationScreen(
    chrome: DestinationChrome,
    sessionBusy: Boolean,
    viewModel: EmailManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(sessionBusy) {
        if (!sessionBusy) viewModel.requestVerification()
    }
    AppScaffold(chrome, tab = IdentityTab.Home, busy = state.busy || sessionBusy) { modifier ->
        VerificationContent(state, sessionBusy, viewModel::requestVerification, viewModel::verifyEmail, modifier)
    }
    IdentityErrorDialog(state.error, onClose = viewModel::clearError)
}

@Composable
private fun VerificationContent(
    state: EmailManagementUiState,
    sessionBusy: Boolean,
    onRetry: () -> Unit,
    onVerify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier, journeySpacing = true) {
        DemoHeading(stringResource(R.string.identity_lab))
        Column(
            Modifier.fillMaxWidth().padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IdentityArtwork(signedIn = false)
            Text(
                stringResource(R.string.verify_your_email),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.verification_delivery_notice),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            if (state.prompt == null) {
                if (state.busy || sessionBusy) CircularProgressIndicator()
                else DemoButton(stringResource(R.string.retry), true, onRetry)
                return@Column
            }
            state.prompt.demoCode?.let { demoCode ->
                Text(
                    stringResource(R.string.local_development_code),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SelectionContainer {
                    Text(demoCode, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
                }
            }
            var code by remember(state.prompt) { mutableStateOf("") }
            val enabled = !state.busy && !sessionBusy
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.verification_code)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )
            DemoButton(
                stringResource(R.string.verify_email),
                enabled = enabled && code.isNotBlank(),
                onClick = { onVerify(code) },
                loading = state.verifying,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun VerificationPreview() = IdentityLabTheme {
    VerificationContent(EmailManagementUiState(prompt = EmailCodePrompt("123456")), false, {}, {})
}
