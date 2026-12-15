package dev.mobileidentitylab.presentation.identity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.session.SessionSnapshot

@Composable
internal fun SessionAccountCard(email: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SessionStatus(SessionSnapshot(status = "authenticated", authenticated = true), showDot = true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Image(
                    painterResource(R.drawable.demo_avatar), contentDescription = stringResource(R.string.demo_account_portrait),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(88.dp).clip(RoundedCornerShape(18.dp)),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.demo_account), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(email, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun SessionStateCard(
    artwork: Int,
    title: String,
    description: String,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painterResource(artwork), contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(166.dp),
            )
            Text(title, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center)
            Text(description, fontSize = 18.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
            actions()
        }
    }
}

@Composable
internal fun OutlinedActionButton(label: String, icon: Int, enabled: Boolean, onClick: () -> Unit, loading: Boolean = false) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(28.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        else Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun SessionExperiments(
    expanded: Boolean,
    onExpand: () -> Unit,
    state: IdentityUiState,
    actions: IdentityScreenCallbacks,
    busy: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(expanded, role = Role.Button, onClick = onExpand),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_demo_flask), contentDescription = null, modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.session_experiments), Modifier.weight(1f).padding(start = 12.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Icon(painterResource(R.drawable.ic_demo_expand), contentDescription = null, modifier = Modifier.rotate(if (expanded) 180f else 0f))
            }
            if (expanded) {
                Text(stringResource(R.string.refresh_strategy), Modifier.padding(top = 8.dp, bottom = 4.dp), fontWeight = FontWeight.Medium)
                DemoOptionMenu(state.refreshStrategy.label(), RefreshStrategy.entries.map { it.label() }, !busy) { index -> actions.selectRefreshStrategy(RefreshStrategy.entries[index]) }
                Text(stringResource(R.string.token_storage), Modifier.padding(top = 10.dp, bottom = 4.dp), fontWeight = FontWeight.Medium)
                DemoOptionMenu(state.tokenStorage.label(), TokenStorageMode.entries.map { it.label() }, !busy) { index -> actions.selectStorage(TokenStorageMode.entries[index]) }
                Text(stringResource(R.string.storage_applies_next_sign_in), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.rotate_refresh_token), Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Switch(state.rotateRefreshToken, actions.setRotateRefreshToken, enabled = !busy)
                }
                HorizontalDivider(Modifier.padding(top = 2.dp, bottom = 4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SessionExperimentAction(
                        stringResource(R.string.expire_demo_session), R.drawable.ic_demo_clock, !busy, actions.expireSession,
                        loading = state.loadingOperation == stringResource(R.string.session_expiration_action),
                    )
                    SessionExperimentAction(
                        stringResource(R.string.revoke_demo_session), R.drawable.ic_demo_delete, !busy, actions.revokeSession,
                        loading = state.loadingOperation == stringResource(R.string.session_revocation_action),
                    )
                    SessionExperimentAction(stringResource(R.string.clear_credentials), R.drawable.ic_demo_delete, !busy, actions.clearCredentials)
                }
            }
        }
    }
}

@Composable
internal fun SessionExperimentAction(label: String, icon: Int, enabled: Boolean, onClick: () -> Unit, loading: Boolean = false) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Text(label, Modifier.weight(1f), textAlign = TextAlign.Start,
                fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun DemoOptionMenu(value: String, options: List<String>, enabled: Boolean, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(value, Modifier.weight(1f), textAlign = TextAlign.Start)
            Icon(painterResource(R.drawable.ic_demo_expand), contentDescription = null, modifier = Modifier.rotate(180f))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(index); expanded = false })
            }
        }
    }
}

@Composable
internal fun RefreshStrategy.label() = when (this) {
    RefreshStrategy.MANUAL -> stringResource(R.string.manual)
    RefreshStrategy.REACTIVE -> stringResource(R.string.reactive)
    RefreshStrategy.PROACTIVE -> stringResource(R.string.proactive)
}

@Composable
internal fun TokenStorageMode.label() = when (this) {
    TokenStorageMode.IN_MEMORY -> stringResource(R.string.in_memory)
    TokenStorageMode.DATASTORE -> stringResource(R.string.datastore)
    TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE -> stringResource(R.string.keystore_encrypted_datastore)
}

internal fun AuthenticationMethod.icon() = when (this) {
    AuthenticationMethod.EMAIL_PASSWORD -> R.drawable.ic_demo_mail
    AuthenticationMethod.PASSKEY -> R.drawable.ic_demo_key
    AuthenticationMethod.GOOGLE -> R.drawable.ic_demo_person
    AuthenticationMethod.FACEBOOK -> R.drawable.ic_demo_people
    AuthenticationMethod.OIDC_PKCE -> R.drawable.ic_demo_provider
}
