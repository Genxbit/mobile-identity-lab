package dev.mobileidentitylab.presentation.identity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.session.SessionSnapshot

@Composable
internal fun DemoHeading(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
}

@Composable
internal fun IdentityArtwork(signedIn: Boolean, compact: Boolean = false) {
    Image(
        painterResource(when {
            signedIn -> R.drawable.demo_card_signed_in
            compact -> R.drawable.demo_card_small
            else -> R.drawable.demo_card_locked
        }),
        contentDescription = null,
        modifier = Modifier.fillMaxWidth().height(if (compact) 140.dp else 246.dp),
    )
}

@Composable
internal fun SessionStatus(session: SessionSnapshot, showDot: Boolean = false) {
    val label = when {
        session.needsVerification -> stringResource(R.string.verification_needed)
        session.canOpenProfile -> stringResource(R.string.simulated_session)
        session.status == "expired" -> stringResource(R.string.session_expired)
        session.status == "revoked" -> stringResource(R.string.session_ended)
        else -> stringResource(R.string.signed_out)
    }
    Surface(
        color = if (session.canOpenProfile) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = CircleShape,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showDot) Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun DemoButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        Text(label, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun TestEmailField(email: String, onEmail: (String) -> Unit, enabled: Boolean, leadingIcon: Int? = null) {
    OutlinedTextField(
        value = email, onValueChange = onEmail, label = { Text(stringResource(R.string.test_email)) },
        placeholder = { Text(stringResource(R.string.test_email_placeholder)) }, singleLine = true,
        enabled = enabled, modifier = Modifier.fillMaxWidth(),
        leadingIcon = leadingIcon?.let { icon -> ({ Icon(painterResource(icon), contentDescription = null) }) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
}

@Composable
internal fun DemoError(message: String, connectionSettings: () -> Unit) {
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
    TextButton(onClick = connectionSettings) { Text(stringResource(R.string.connection_settings)) }
}

@Composable
internal fun HowItWorked(description: String, label: String? = null) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = expanded, role = Role.Button, onClick = { expanded = !expanded })
            .heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label ?: stringResource(R.string.how_this_worked), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Icon(painterResource(R.drawable.ic_demo_expand), contentDescription = null,
            modifier = Modifier.rotate(if (expanded) 180f else 0f))
    }
    if (expanded) Text(description, Modifier.padding(bottom = 16.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

@Composable
internal fun JourneyHeading(text: String, hero: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        fontSize = if (hero) 40.sp else 32.sp,
        lineHeight = if (hero) 46.sp else 36.sp,
        letterSpacing = (-0.8).sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
internal fun JourneyBody(text: String) {
    Text(text, fontSize = 17.sp, lineHeight = 23.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun MethodChoice(method: AuthenticationMethod, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = when (method) {
        AuthenticationMethod.EMAIL_PASSWORD -> stringResource(R.string.email)
        AuthenticationMethod.PASSKEY -> stringResource(R.string.passkey)
        AuthenticationMethod.GOOGLE -> stringResource(R.string.google)
        AuthenticationMethod.FACEBOOK -> stringResource(R.string.facebook)
        AuthenticationMethod.OIDC_PKCE -> stringResource(R.string.oidc)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(method.icon()), contentDescription = null, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (method == AuthenticationMethod.OIDC_PKCE) {
                    Text(stringResource(R.string.not_configured), style = MaterialTheme.typography.bodySmall)
                }
            }
            RadioButton(selected = selected, onClick = null, enabled = enabled)
        }
    }
}

@Composable
internal fun JourneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    keyboardType: KeyboardType,
    imeAction: ImeAction = ImeAction.Done,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
    leadingIcon: Int? = null,
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, enabled = enabled, singleLine = true,
        placeholder = { Text(label, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).semantics { contentDescription = label },
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant),
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        trailingIcon = trailingIcon,
        leadingIcon = leadingIcon?.let { icon -> ({ Icon(painterResource(icon), contentDescription = null) }) },
    )
}
