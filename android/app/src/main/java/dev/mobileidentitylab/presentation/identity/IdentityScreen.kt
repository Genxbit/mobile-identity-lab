package dev.mobileidentitylab.presentation.identity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode

@Composable
fun IdentityScreen(viewModel: IdentityViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    IdentityContent(state, IdentityScreenActions(
        configureBackendUrl = viewModel::configureBackendUrl,
        checkBackend = viewModel::checkBackend,
        selectMethod = viewModel::selectMethod,
        register = viewModel::register,
        login = viewModel::login,
        registerPasskey = viewModel::registerPasskey,
        selectStorage = viewModel::selectStorage,
        selectRefreshStrategy = viewModel::selectRefreshStrategy,
        setRotateRefreshToken = viewModel::setRotateRefreshToken,
        setValidateNonce = viewModel::setValidateNonce,
        setRequireMfa = viewModel::setRequireMfa,
        refreshSession = viewModel::refreshSession,
        loadProtectedProfile = viewModel::loadProtectedProfile,
        expireSession = viewModel::expireSession,
        revokeSession = viewModel::revokeSession,
        clearCredentials = viewModel::clearCredentials,
        logout = viewModel::logout,
        enrollMfa = viewModel::enrollMfa,
        createMfaChallenge = viewModel::createMfaChallenge,
        verifyMfa = viewModel::verifyMfa,
        startAccountRecovery = viewModel::startAccountRecovery,
        completeAccountRecovery = viewModel::completeAccountRecovery,
        startEmailVerification = viewModel::startEmailVerification,
        verifyEmail = viewModel::verifyEmail,
        requestEmailChange = viewModel::requestEmailChange,
        testAgeAssurance = viewModel::testAgeAssurance,
        loadCapabilities = viewModel::loadCapabilities,
        resetLab = viewModel::resetLab,
    ), modifier)
}

data class IdentityScreenActions(
    val configureBackendUrl: (String) -> Unit = {}, val checkBackend: () -> Unit = {},
    val selectMethod: (AuthenticationMethod) -> Unit = {}, val register: (String, String) -> Unit = { _, _ -> },
    val login: (String, String) -> Unit = { _, _ -> }, val registerPasskey: (String) -> Unit = {},
    val selectStorage: (TokenStorageMode) -> Unit = {}, val selectRefreshStrategy: (RefreshStrategy) -> Unit = {},
    val setRotateRefreshToken: (Boolean) -> Unit = {}, val setValidateNonce: (Boolean) -> Unit = {},
    val setRequireMfa: (Boolean) -> Unit = {}, val refreshSession: () -> Unit = {},
    val loadProtectedProfile: () -> Unit = {}, val expireSession: () -> Unit = {},
    val revokeSession: () -> Unit = {}, val clearCredentials: () -> Unit = {}, val logout: () -> Unit = {},
    val enrollMfa: () -> Unit = {}, val createMfaChallenge: () -> Unit = {}, val verifyMfa: (String) -> Unit = {},
    val startAccountRecovery: (String) -> Unit = {}, val completeAccountRecovery: (String, String) -> Unit = { _, _ -> },
    val startEmailVerification: () -> Unit = {}, val verifyEmail: (String) -> Unit = {},
    val requestEmailChange: (String) -> Unit = {}, val testAgeAssurance: (String) -> Unit = {},
    val loadCapabilities: () -> Unit = {}, val resetLab: () -> Unit = {},
)

@Composable
fun IdentityContent(state: IdentityUiState, actions: IdentityScreenActions, modifier: Modifier = Modifier) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var newEmail by rememberSaveable { mutableStateOf("") }
    var backendUrl by rememberSaveable(state.backendUrl) { mutableStateOf(state.backendUrl) }
    var ageSignal by rememberSaveable { mutableStateOf("under-13") }

    MaterialTheme {
        Surface(modifier = modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Mobile Identity Lab", style = MaterialTheme.typography.headlineMedium)
                Text("Complete lab skeleton · all authentication behavior is simulated", style = MaterialTheme.typography.bodyMedium)

                LabSection("Backend") {
                    OutlinedTextField(backendUrl, { backendUrl = it }, label = { Text("Backend base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { actions.configureBackendUrl(backendUrl) }) { Text("Save URL") }
                        Button(onClick = actions.checkBackend) { Text("Check health") }
                    }
                    Text("${state.backendMessage} · ${state.backendUrl}")
                }

                LabSection("Authentication") {
                    SelectionRow("Method", AuthenticationMethod.entries, state.method, actions.selectMethod) { it.label() }
                    OutlinedTextField(email, { email = it }, label = { Text("Test email") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    if (state.method == AuthenticationMethod.EMAIL_PASSWORD) {
                        OutlinedTextField(password, { password = it }, label = { Text("Test password") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !state.isLoading, onClick = { actions.register(email, password) }) { Text("Register") }
                            Button(enabled = !state.isLoading, onClick = { actions.login(email, password) }) { Text("Login") }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.method == AuthenticationMethod.PASSKEY) Button(enabled = !state.isLoading, onClick = { actions.registerPasskey(email) }) { Text("Register passkey") }
                            Button(enabled = !state.isLoading, onClick = { actions.login(email, password) }) { Text("Continue") }
                        }
                    }
                    if (state.method == AuthenticationMethod.GOOGLE) ToggleLine("Validate Google nonce", state.validateNonce, actions.setValidateNonce)
                    ToggleLine("Require MFA at next login", state.requireMfa, actions.setRequireMfa)
                    Text("Credential Manager, passkeys, Google and Facebook use platform stubs. OIDC/PKCE needs an external authorization server.", style = MaterialTheme.typography.bodySmall)
                }

                LabSection("Session and tokens") {
                    Text("State: ${state.session.status} · ${state.session.userId ?: "no user"}${if (state.session.requiresMfa) " · MFA required" else ""}")
                    Text("${state.session.message}")
                    SelectionRow("Storage", TokenStorageMode.entries, state.tokenStorage, actions.selectStorage) { it.label() }
                    Text("Only in-memory storage holds simulated tokens. DataStore and Keystore options are stubs.", style = MaterialTheme.typography.bodySmall)
                    SelectionRow("Refresh", RefreshStrategy.entries, state.refreshStrategy, actions.selectRefreshStrategy) { it.label() }
                    ToggleLine("Rotate refresh token", state.rotateRefreshToken, actions.setRotateRefreshToken)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !state.isLoading, onClick = actions.refreshSession) { Text("Refresh now") }
                        Button(onClick = actions.loadProtectedProfile) { Text("Protected profile") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = actions.expireSession) { Text("Expire session") }
                        TextButton(onClick = actions.revokeSession) { Text("Revoke session") }
                        TextButton(onClick = actions.clearCredentials) { Text("Clear credentials") }
                    }
                    Button(onClick = actions.logout) { Text("Logout") }
                    if (state.profile.isNotEmpty()) Text("Profile: ${state.profile.entries.joinToString { "${it.key}=${it.value}" }}")
                }

                LabSection("MFA") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = actions.enrollMfa) { Text("Enroll") }
                        Button(onClick = actions.createMfaChallenge) { Text("Create challenge") }
                    }
                    OutlinedTextField(code, { code = it }, label = { Text("Demo verification code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = { actions.verifyMfa(code) }) { Text("Verify MFA") }
                }

                LabSection("Recovery and email") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { actions.startAccountRecovery(email) }) { Text("Start recovery") }
                        Button(onClick = { actions.completeAccountRecovery(email, code) }) { Text("Complete recovery") }
                    }
                    OutlinedTextField(newEmail, { newEmail = it }, label = { Text("New email") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { actions.requestEmailChange(newEmail) }) { Text("Request email change") }
                        Button(onClick = { actions.verifyEmail(code) }) { Text("Verify email/code") }
                    }
                }

                LabSection("Age Signals") {
                    SelectionRow("Demo signal", listOf("under-13", "13-15", "16-17", "18-plus", "unknown"), ageSignal, { ageSignal = it }) { it }
                    Button(onClick = { actions.testAgeAssurance(ageSignal) }) { Text("Test Age Signals account link") }
                }

                LabSection("Feature status") {
                    Button(onClick = actions.loadCapabilities) { Text("Load backend capabilities (dev control)") }
                    state.features.forEach { (feature, status) -> Text("${feature.replace('_', ' ').replaceFirstChar(Char::uppercase)} · ${status.replace('-', ' ')}") }
                }

                LabSection("Current result and event log") {
                    Text(state.message)
                    state.demoCode?.let { Text("Demo-only code: $it") }
                    state.events.asReversed().forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }

                LabSection("Lab controls") {
                    Text("Development-only endpoints. Start the server with LAB_CONTROLS_ENABLED=true.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = actions.resetLab) { Text("Reset lab") }
                }
                Text("Simulated results are for learning only. Never enter real credentials.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IdentityContentPreview() {
    MaterialTheme { IdentityContent(IdentityUiState(), IdentityScreenActions()) }
}

@Composable
private fun LabSection(title: String, content: @Composable () -> Unit) {
    var expanded by rememberSaveable(title) { mutableStateOf(title == "Backend" || title == "Authentication" || title == "Session and tokens") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { expanded = !expanded }) { Text("${if (expanded) "▼" else "▶"} $title", style = MaterialTheme.typography.titleMedium) }
            if (expanded) { HorizontalDivider(); content() }
        }
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(1f)); Switch(checked, onCheckedChange)
    }
}

@Composable
private fun <T> SelectionRow(title: String, options: List<T>, selected: T, onSelected: (T) -> Unit, label: (T) -> String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        options.forEach { option ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected == option, onClick = { onSelected(option) })
                Text(label(option), modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

private fun AuthenticationMethod.label() = when (this) {
    AuthenticationMethod.EMAIL_PASSWORD -> "Email / password"
    AuthenticationMethod.PASSKEY -> "Passkey"
    AuthenticationMethod.GOOGLE -> "Google Sign-In"
    AuthenticationMethod.FACEBOOK -> "Facebook Login"
    AuthenticationMethod.OIDC_PKCE -> "OIDC / PKCE"
}
private fun TokenStorageMode.label() = when (this) {
    TokenStorageMode.IN_MEMORY -> "In-memory"
    TokenStorageMode.DATASTORE -> "Plain DataStore (stub)"
    TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE -> "Keystore encrypted DataStore (stub)"
}
private fun RefreshStrategy.label() = when (this) {
    RefreshStrategy.MANUAL -> "Manual"
    RefreshStrategy.REACTIVE -> "Reactive"
    RefreshStrategy.PROACTIVE -> "Proactive"
}
