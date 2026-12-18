package dev.mobileidentitylab.presentation.feature.signin.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoHeading
import dev.mobileidentitylab.presentation.components.IdentityArtwork
import dev.mobileidentitylab.presentation.components.JourneyBody
import dev.mobileidentitylab.presentation.components.JourneyField
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.components.JourneyHero
import dev.mobileidentitylab.presentation.components.SecondaryDemoButton
import dev.mobileidentitylab.presentation.components.TestEmailField
import dev.mobileidentitylab.presentation.feature.signin.SignInAction
import dev.mobileidentitylab.presentation.feature.signin.SignInUiState

@Composable
internal fun ProviderSignIn(state: SignInUiState, busy: Boolean, onSignIn: () -> Unit) {
    val method = state.method
    val configured = when (method) {
        AuthenticationMethod.PASSKEY -> state.passkeyConfigured
        AuthenticationMethod.GOOGLE -> state.googleConfigured
        AuthenticationMethod.FACEBOOK -> state.facebookConfigured
        AuthenticationMethod.OIDC_PKCE -> state.oidcConfigured
        AuthenticationMethod.EMAIL_PASSWORD -> return
    }
    val browserSignIn = method == AuthenticationMethod.OIDC_PKCE
    val description = when (method) {
        AuthenticationMethod.PASSKEY -> if (configured) R.string.choose_a_passkey_saved_for_this_app else R.string.passkey_domain_required
        AuthenticationMethod.OIDC_PKCE -> if (configured) R.string.oidc_browser_flow_ready else R.string.oidc_setup_required
        else -> R.string.provider_sign_in_configuration_required
    }

    if (browserSignIn) {
        DemoHeading(stringResource(R.string.external_sign_in))
        Text(stringResource(description))
    } else {
        val title = when (method) {
            AuthenticationMethod.PASSKEY -> stringResource(R.string.sign_in_with_a_passkey)
            AuthenticationMethod.GOOGLE -> stringResource(R.string.continue_with_method, stringResource(R.string.google_sign_in))
            else -> stringResource(R.string.continue_with_method, stringResource(R.string.facebook_login))
        }
        JourneyHero(title, signedIn = false, compact = true, spacing = 35.dp)
        JourneyBody(stringResource(description), Modifier.padding(top = 16.dp))
    }
    DemoButton(
        label = stringResource(if (browserSignIn) R.string.continue_with_oidc else R.string.sign_in),
        enabled = !busy && configured,
        onClick = onSignIn,
        loading = state.loadingAction == SignInAction.ProviderSignIn,
        modifier = Modifier.padding(top = if (browserSignIn) 20.dp else 60.dp),
    )
}

@Composable
internal fun EmailSignInForm(
    state: SignInUiState,
    busy: Boolean,
    onEmail: (String) -> Unit,
    onLogin: (String) -> Unit,
    onRegister: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    if (!keyboardOpen) IdentityArtwork(signedIn = false, compact = true)
    JourneyHeading(
        stringResource(R.string.sign_in_with_email),
        modifier = Modifier.padding(top = if (keyboardOpen) 12.dp else 35.dp),
    )
    JourneyBody(stringResource(R.string.use_a_test_account), Modifier.padding(top = 16.dp))
    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        TestEmailField(state.email, onEmail, enabled = !busy, imeAction = ImeAction.Next)
        SignInPasswordField(password, onPassword = { password = it }, enabled = !busy)
    }
    Text(
        stringResource(R.string.test_account_password_requirement),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (state.showRequiredFields) {
        Text(
            text = stringResource(R.string.enter_a_test_email_and_password),
            modifier = Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.error,
        )
    }
    Column(
        Modifier.padding(top = if (keyboardOpen) 24.dp else 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DemoButton(stringResource(R.string.sign_in), !busy, { onLogin(password) }, loading = state.loadingAction == SignInAction.SignIn)
        SecondaryDemoButton(stringResource(R.string.create_test_account), !busy, { onRegister(password) }, loading = state.loadingAction == SignInAction.Register)
    }
}

@Composable
private fun SignInPasswordField(password: String, onPassword: (String) -> Unit, enabled: Boolean) {
    var visible by remember { mutableStateOf(false) }
    JourneyField(
        value = password,
        onValueChange = onPassword,
        label = stringResource(R.string.test_password),
        enabled = enabled,
        keyboardType = KeyboardType.Password,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        leadingIcon = R.drawable.ic_demo_lock,
        trailingIcon = {
            val icon = if (visible) R.drawable.ic_demo_eye_off else R.drawable.ic_demo_eye
            val description = if (visible) R.string.hide_test_password else R.string.show_test_password
            IconButton(onClick = { visible = !visible }, enabled = enabled) {
                Icon(painterResource(icon), contentDescription = stringResource(description))
            }
        },
    )
}
