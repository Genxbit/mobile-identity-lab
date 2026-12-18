package dev.mobileidentitylab.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.feature.identity.needsEmailVerification
import dev.mobileidentitylab.presentation.feature.identity.needsVerification

@Composable
internal fun DemoButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
    leadingIcon: Int? = null,
) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 54.dp)) {
        if (!loading && leadingIcon != null) {
            Icon(painterResource(leadingIcon), null, Modifier.padding(end = 8.dp).size(20.dp))
        }
        ActionLabel(label, loading)
    }
}

@Composable
internal fun SecondaryDemoButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    loading: Boolean = false,
) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
        ActionLabel(label, loading)
    }
}

@Composable
private fun ActionLabel(label: String, loading: Boolean) {
    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    Text(
        label,
        Modifier.padding(start = if (loading) 8.dp else 0.dp),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
internal fun JourneyInput(
    @StringRes label: Int,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Number,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    readOnly: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        readOnly = readOnly,
        singleLine = true,
        placeholder = { Text(stringResource(label)) },
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = MaterialTheme.shapes.large,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
            unfocusedBorderColor = Color.Transparent,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceBright,
            disabledBorderColor = Color.Transparent,
        ),
    )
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
    placeholder: String? = null,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, enabled = enabled, singleLine = true,
        label = { Text(label) },
        placeholder = if (placeholder == null) null else ({ Text(placeholder) }),
        modifier = modifier.fillMaxWidth(),
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        trailingIcon = trailingIcon,
        leadingIcon = leadingIcon?.let { icon -> ({ Icon(painterResource(icon), contentDescription = null) }) },
    )
}

@Composable
internal fun TestEmailField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    imeAction: ImeAction = ImeAction.Done,
    modifier: Modifier = Modifier,
) = JourneyField(
    value, onValueChange, stringResource(R.string.test_email), enabled, KeyboardType.Email,
    imeAction = imeAction, leadingIcon = R.drawable.ic_demo_mail, modifier = modifier,
)

@Composable
internal fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    @StringRes label: Int = R.string.demo_code,
    keyboardType: KeyboardType = KeyboardType.Number,
) = JourneyField(
    value, onValueChange, stringResource(label), enabled, keyboardType,
    leadingIcon = R.drawable.ic_demo_key,
)

@Composable
internal fun CodeEntry(
    code: String,
    onCodeChange: (String) -> Unit,
    @StringRes submitLabel: Int,
    busy: Boolean,
    onSubmit: (String) -> Unit,
    @StringRes fieldLabel: Int = R.string.demo_code,
    keyboardType: KeyboardType = KeyboardType.Number,
    canSubmit: Boolean = code.isNotBlank(),
    loading: Boolean = busy,
) {
    CodeField(code, onCodeChange, enabled = !busy, label = fieldLabel, keyboardType = keyboardType)
    DemoButton(stringResource(submitLabel), !busy && canSubmit, { onSubmit(code) }, loading = loading)
}

@Composable
internal fun JourneyHero(
    title: String,
    signedIn: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    spacing: Dp = 25.dp,
    headingModifier: Modifier = Modifier,
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = if (compact) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        IdentityArtwork(signedIn, compact)
        JourneyHeading(title, hero = !compact, modifier = headingModifier)
    }
}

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
        modifier = if (compact) Modifier.fillMaxWidth().height(140.dp)
        else Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1.5f),
    )
}

@Composable
internal fun SessionStatus(session: SessionSnapshot, modifier: Modifier = Modifier) {
    val label = when {
        session.needsVerification || session.needsEmailVerification -> stringResource(R.string.verification_needed)
        session.canOpenProfile -> stringResource(if (session.simulated) R.string.simulated_session else R.string.verified_account)
        session.status == "expired" -> stringResource(R.string.session_expired)
        session.status == "revoked" -> stringResource(R.string.session_ended)
        else -> stringResource(R.string.signed_out)
    }
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = CircleShape,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val icon = when {
                !session.canOpenProfile -> R.drawable.ic_status_lock
                session.simulated -> R.drawable.ic_demo_flask
                else -> R.drawable.ic_status_verified
            }
            Icon(painterResource(icon), null, Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun JourneyHeading(text: String, hero: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        textAlign = if (hero) TextAlign.Center else TextAlign.Start,
        style = MaterialTheme.typography.headlineLarge,
    )
}

@Composable
internal fun JourneyBody(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
