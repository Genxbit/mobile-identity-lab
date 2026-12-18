package dev.mobileidentitylab.presentation.feature.signin

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun SignInMethodsScreen(
    chrome: DestinationChrome,
    onSignIn: (AuthenticationMethod) -> Unit,
) {
    var selection by rememberSaveable { mutableStateOf(AuthenticationMethod.EMAIL_PASSWORD) }
    val method = selection.takeIf { it.availableInChooser } ?: AuthenticationMethod.EMAIL_PASSWORD
    AppScaffold(chrome) { modifier ->
        SignInMethodsContent(
            selectedMethod = method,
            onSelectMethod = { selection = it },
            onContinue = { onSignIn(method) },
            modifier = modifier,
        )
    }
}

@Composable
private fun SignInMethodsContent(
    selectedMethod: AuthenticationMethod,
    onSelectMethod: (AuthenticationMethod) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier, journeySpacing = true) {
        Image(
            painterResource(R.drawable.demo_card_locked),
            contentDescription = null,
            modifier = Modifier.align(Alignment.CenterHorizontally).width(200.dp),
        )
        Text(
            stringResource(R.string.choose_a_sign_in_method),
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.sign_in_method_subtitle),
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            textAlign = TextAlign.Center,
        )
        Column(Modifier.padding(top = 22.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AuthenticationMethod.entries.forEach { method ->
                MethodChoice(
                    method = method,
                    selected = method == selectedMethod,
                    enabled = method.availableInChooser,
                    onClick = { onSelectMethod(method) },
                )
            }
        }
        DemoButton(stringResource(R.string.continue_action), enabled = true, onClick = onContinue, modifier = Modifier.padding(top = 20.dp))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SignInMethodsScreenPreview() = IdentityLabTheme {
    SignInMethodsContent(
        selectedMethod = AuthenticationMethod.EMAIL_PASSWORD,
        onSelectMethod = { _ -> },
        onContinue = {},
    )
}

@Composable
private fun MethodChoice(method: AuthenticationMethod, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = when (method) {
        AuthenticationMethod.EMAIL_PASSWORD -> stringResource(R.string.email)
        AuthenticationMethod.PASSKEY -> stringResource(R.string.passkey)
        AuthenticationMethod.GOOGLE -> stringResource(R.string.google)
        AuthenticationMethod.FACEBOOK -> stringResource(R.string.facebook)
        AuthenticationMethod.OIDC_PKCE -> stringResource(R.string.oidc)
    }
    ListItem(
        modifier = Modifier.clip(MaterialTheme.shapes.large)
            .alpha(if (enabled) 1f else 0.55f)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        headlineContent = { Text(label, style = MaterialTheme.typography.titleMedium) },
        supportingContent = when {
            !enabled -> ({ Text(stringResource(R.string.domain_setup_required)) })
            method == AuthenticationMethod.OIDC_PKCE -> ({ Text(stringResource(R.string.not_configured)) })
            else -> null
        },
        leadingContent = { Icon(painterResource(method.icon()), contentDescription = null) },
        trailingContent = { RadioButton(selected = selected, enabled = enabled, onClick = null) },
        colors = ListItemDefaults.colors(
            leadingIconColor = MaterialTheme.colorScheme.onSurface,
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            else MaterialTheme.colorScheme.surface,
        ),
    )
}

private val AuthenticationMethod.availableInChooser: Boolean
    get() = this != AuthenticationMethod.PASSKEY || BuildConfig.PASSKEY_CONFIGURED

private fun AuthenticationMethod.icon() = when (this) {
    AuthenticationMethod.EMAIL_PASSWORD -> R.drawable.ic_method_mail
    AuthenticationMethod.PASSKEY -> R.drawable.ic_method_key
    AuthenticationMethod.GOOGLE -> R.drawable.ic_method_person
    AuthenticationMethod.FACEBOOK -> R.drawable.ic_method_people
    AuthenticationMethod.OIDC_PKCE -> R.drawable.ic_method_provider
}
