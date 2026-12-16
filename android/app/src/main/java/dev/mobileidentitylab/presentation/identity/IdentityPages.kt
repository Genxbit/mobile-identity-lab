package dev.mobileidentitylab.presentation.identity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun demoNavigationColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onSurface,
    selectedTextColor = MaterialTheme.colorScheme.onSurface,
    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurface,
    unselectedTextColor = MaterialTheme.colorScheme.onSurface,
)

@Composable
internal fun DemoContent(
    page: DemoPage,
    state: IdentityUiState = IdentityUiState(),
    email: String = "",
    password: String = "",
    code: String = "",
    onEmail: (String) -> Unit = {},
    onPassword: (String) -> Unit = {},
    onCode: (String) -> Unit = {},
    actions: IdentityScreenCallbacks = IdentityScreenCallbacks(),
    startDemo: () -> Unit = {},
    continueWithMethod: () -> Unit = {},
    openProfile: () -> Unit = {},
    openPanel: (DeveloperToolPanel) -> Unit = {},
    openExplorePage: (DemoPage) -> Unit = {},
    openPasskeySetup: () -> Unit = {},
    signInWithPasskey: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var demoEmail by rememberSaveable(page) { mutableStateOf("") }
    var demoCode by remember(page) { mutableStateOf("") }
    var recoveryPassword by remember(page) { mutableStateOf("") }
    var ageScenario by rememberSaveable { mutableStateOf("16-17") }
    var recoveryStarted by rememberSaveable(page) { mutableStateOf(false) }
    var verificationStarted by rememberSaveable(page) { mutableStateOf(false) }
    var experimentsExpanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        key(page) {
            val followsSignInBoard = page in setOf(DemoPage.Home, DemoPage.Methods, DemoPage.SignIn, DemoPage.SignedIn)
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (followsSignInBoard) 16.dp else 24.dp)
                    .padding(bottom = 24.dp, top = if (followsSignInBoard) 0.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (followsSignInBoard) 0.dp else 16.dp),
            ) {
                val busy = state.isLoading
                when (page) {
                    DemoPage.Home -> {
                        Spacer(Modifier.height(32.dp))
                        IdentityArtwork(state.session.canOpenProfile)
                        Spacer(Modifier.height(25.dp))
                        JourneyHeading(stringResource(R.string.sign_in_your_way), hero = true)
                        Spacer(Modifier.height(16.dp))
                        JourneyBody(stringResource(R.string.see_how_signing_in_unlocks_a_profile))
                        Spacer(Modifier.height(48.dp))
                        DemoButton(if (state.session.canOpenProfile) stringResource(R.string.continue_demo) else stringResource(R.string.start_a_demo), !busy, startDemo)
                        Spacer(Modifier.height(28.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            SessionStatus(state.session, showDot = true)
                        }
                    }
                    DemoPage.Explore -> {
                        JourneyHeading(stringResource(R.string.explore))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExploreDestination(stringResource(R.string.set_up_a_passkey), R.drawable.ic_demo_key, onClick = openPasskeySetup)
                            ExploreDestination(stringResource(R.string.protect_an_account), R.drawable.ic_demo_shield_outline) { openExplorePage(DemoPage.ProtectAccount) }
                            ExploreDestination(stringResource(R.string.recover_access), R.drawable.ic_demo_recovery) { openExplorePage(DemoPage.Recovery) }
                            ExploreDestination(stringResource(R.string.manage_your_email), R.drawable.ic_demo_mail) { openExplorePage(DemoPage.ManageEmail) }
                            ExploreDestination(stringResource(R.string.explore_age_assurance), R.drawable.ic_demo_person, ageAssurance = true) { openExplorePage(DemoPage.AgeAssurance) }
                        }
                    }
                    DemoPage.PasskeySetup -> {
                        JourneyHeading(stringResource(R.string.set_up_a_passkey))
                        FeatureHero(R.drawable.ic_demo_key, stringResource(R.string.create_a_passkey_for_your_verified_account))
                        InfoBanner(stringResource(R.string.passkeys_use_credential_manager_and_server_verification), R.drawable.ic_demo_info)
                        state.session.userId?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        if (state.demoPasskeyEmail != null) {
                            InfoBanner(stringResource(R.string.passkey_created_you_can_now_try_signing_in), R.drawable.ic_demo_shield, positive = true)
                            DemoButton(stringResource(R.string.try_passkey_sign_in), !busy && !state.session.canOpenProfile, signInWithPasskey)
                            if (state.session.canOpenProfile) Text(stringResource(R.string.sign_out_of_your_current_demo_session_to_try_this_passkey))
                        } else {
                            DemoButton(stringResource(R.string.create_passkey), !busy && state.session.canOpenProfile, {
                                actions.registerPasskey(state.session.userId.orEmpty())
                            }, loading = state.loadingOperation == stringResource(R.string.passkey_registration_action))
                            if (!state.session.canOpenProfile) Text(stringResource(R.string.sign_in_and_verify_email_before_creating_a_passkey))
                        }
                    }
                    DemoPage.ProtectAccount -> {
                        JourneyHeading(stringResource(R.string.protect_your_account))
                        FeatureHero(R.drawable.ic_demo_shield_outline, stringResource(R.string.mfa_server_enforced_description))
                        if (state.mfaEnabled) {
                            InfoBanner(stringResource(R.string.authenticator_is_enabled), R.drawable.ic_demo_shield, positive = true)
                        } else if (state.mfaSetupSecret == null) {
                            DemoButton(stringResource(R.string.set_up_authenticator), !busy && state.session.canOpenProfile, actions.enrollMfa,
                                loading = state.loadingOperation == stringResource(R.string.mfa_enrollment_action))
                            if (!state.session.canOpenProfile) CenterNote(stringResource(R.string.sign_in_before_mfa_setup))
                        } else {
                            JourneyBody(stringResource(R.string.add_this_key_to_authenticator))
                            Text(state.mfaSetupSecret, style = MaterialTheme.typography.titleMedium)
                            state.mfaProvisioningUri?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            JourneyField(demoCode, { demoCode = it }, stringResource(R.string.authenticator_code), !busy, KeyboardType.Number,
                                leadingIcon = R.drawable.ic_demo_key)
                            DemoButton(stringResource(R.string.confirm_authenticator), !busy && demoCode.length == 6,
                                { actions.confirmMfaEnrollment(demoCode.trim()) }, loading = state.loadingOperation == stringResource(R.string.mfa_enrollment_action))
                        }
                    }
                    DemoPage.Recovery -> {
                        JourneyHeading(if (recoveryStarted) stringResource(R.string.finish_account_recovery) else stringResource(R.string.recover_access))
                        if (!recoveryStarted) {
                            JourneyField(demoEmail, { demoEmail = it }, stringResource(R.string.test_email), !busy, KeyboardType.Email,
                                leadingIcon = R.drawable.ic_demo_mail)
                            DemoButton(stringResource(R.string.start_demo_recovery), !busy && demoEmail.isNotBlank(), {
                                recoveryStarted = true
                                actions.startAccountRecovery(demoEmail.trim())
                            }, loading = state.loadingOperation == stringResource(R.string.account_recovery_action))
                            CenterNote(stringResource(R.string.no_email_will_be_sent))
                        } else {
                            JourneyBody(stringResource(R.string.use_the_code_shown_in_this_demo))
                            state.demoCode?.let { DemoCodeCard(it) }
                            JourneyField(demoCode, { demoCode = it }, stringResource(R.string.demo_code), !busy, KeyboardType.Number,
                                leadingIcon = R.drawable.ic_demo_key)
                            JourneyField(recoveryPassword, { recoveryPassword = it }, stringResource(R.string.new_test_password), !busy, KeyboardType.Password,
                                visualTransformation = PasswordVisualTransformation(),
                                leadingIcon = R.drawable.ic_demo_lock)
                            CenterNote(stringResource(R.string.test_account_password_requirement))
                            DemoButton(stringResource(R.string.confirm_recovery), !busy && demoCode.isNotBlank() && recoveryPassword.isNotBlank(), {
                                actions.completeAccountRecovery(demoEmail.trim(), demoCode.trim(), recoveryPassword)
                            }, loading = state.loadingOperation == stringResource(R.string.recovery_completion_action))
                        }
                    }
                    DemoPage.ManageEmail -> {
                        JourneyHeading(stringResource(R.string.manage_your_email))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ExploreDestination(stringResource(R.string.verify_demo_email), R.drawable.ic_demo_mail_check) { openExplorePage(DemoPage.VerifyEmail) }
                            ExploreDestination(stringResource(R.string.change_demo_email), R.drawable.ic_demo_mail_edit) { openExplorePage(DemoPage.ChangeEmail) }
                        }
                        CenterNote(stringResource(R.string.no_email_will_be_sent))
                    }
                    DemoPage.VerifyEmail -> {
                        JourneyHeading(stringResource(R.string.verify_demo_email))
                        FeatureHero(R.drawable.ic_demo_mail, stringResource(R.string.confirm_your_demo_email_address))
                        if (!verificationStarted) {
                            DemoButton(stringResource(R.string.start_demo_email_verification), !busy, {
                                verificationStarted = true
                                actions.startEmailVerification()
                            }, loading = state.loadingOperation == stringResource(R.string.email_verification_action))
                        } else {
                            state.demoCode?.let { DemoCodeCard(it) }
                            JourneyField(demoCode, { demoCode = it }, stringResource(R.string.demo_code), !busy, KeyboardType.Number,
                                leadingIcon = R.drawable.ic_demo_key)
                            DemoButton(stringResource(R.string.verify_email), !busy && demoCode.isNotBlank(), { actions.verifyEmail(demoCode.trim()) }, loading = state.loadingOperation == stringResource(R.string.email_verification_action))
                        }
                        CenterNote(stringResource(R.string.no_email_will_be_sent))
                    }
                    DemoPage.ChangeEmail -> {
                        JourneyHeading(stringResource(R.string.change_demo_email))
                        Text(stringResource(R.string.new_test_email), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        JourneyField(demoEmail, { demoEmail = it }, stringResource(R.string.new_email_placeholder), !busy,
                            KeyboardType.Email, leadingIcon = R.drawable.ic_demo_mail)
                        DemoButton(stringResource(R.string.request_email_change), !busy && demoEmail.isNotBlank(), { actions.requestEmailChange(demoEmail.trim()) }, loading = state.loadingOperation == stringResource(R.string.email_change_action))
                        if (state.demoCode != null) {
                            JourneyBody(stringResource(R.string.confirm_the_change_with_the_demo_code))
                            DemoCodeCard(state.demoCode)
                            JourneyField(demoCode, { demoCode = it }, stringResource(R.string.demo_code), !busy, KeyboardType.Number,
                                leadingIcon = R.drawable.ic_demo_key)
                            DemoButton(stringResource(R.string.confirm_email_change), !busy && demoCode.isNotBlank(), { actions.verifyEmail(demoCode.trim()) }, loading = state.loadingOperation == stringResource(R.string.email_verification_action))
                        }
                        CenterNote(stringResource(R.string.no_email_will_be_sent))
                    }
                    DemoPage.AgeAssurance -> {
                        JourneyHeading(stringResource(R.string.explore_age_assurance))
                        Text(stringResource(R.string.age_assurance_simulation_intro))
                        AgeAssuranceScenarioPicker(ageScenario, { ageScenario = it })
                        DemoButton(stringResource(R.string.run_demo), !busy, { actions.testAgeAssurance(ageScenario) }, loading = state.loadingOperation == stringResource(R.string.age_assurance_simulation_action))
                        InfoBanner(stringResource(R.string.age_assurance_simulation_disclaimer), R.drawable.ic_demo_info)
                    }
                    DemoPage.Methods -> {
                        IdentityArtwork(signedIn = false, compact = true)
                        Spacer(Modifier.height(18.dp))
                        JourneyHeading(stringResource(R.string.choose_a_sign_in_method), modifier = Modifier.widthIn(max = 300.dp))
                        Spacer(Modifier.height(22.dp))
                        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AuthenticationMethod.entries.forEach { method ->
                                MethodChoice(method, method == state.method, !busy) { actions.selectMethod(method) }
                            }
                        }
                        Spacer(Modifier.height(34.dp))
                        DemoButton(stringResource(R.string.continue_action), !busy, continueWithMethod)
                    }
                    DemoPage.SignIn -> {
                        if (state.method == AuthenticationMethod.OIDC_PKCE) {
                            DemoHeading(stringResource(R.string.external_sign_in))
                            Text(stringResource(if (state.oidcConfigured) R.string.oidc_browser_flow_ready else R.string.oidc_setup_required))
                            Spacer(Modifier.height(20.dp))
                            DemoButton(stringResource(R.string.continue_with_oidc), !busy && state.oidcConfigured, {
                                actions.login("", "")
                            }, loading = state.loadingOperation == stringResource(R.string.oidc_pkce_action))
                        } else {
                            val emailMethod = state.method == AuthenticationMethod.EMAIL_PASSWORD
                            val passkeyMethod = state.method == AuthenticationMethod.PASSKEY
                            val providerConfigured = when (state.method) {
                                AuthenticationMethod.GOOGLE -> state.googleConfigured
                                AuthenticationMethod.FACEBOOK -> state.facebookConfigured
                                else -> true
                            }
                            val loginAction = when (state.method) {
                                AuthenticationMethod.EMAIL_PASSWORD -> stringResource(R.string.email_login_action)
                                AuthenticationMethod.PASSKEY -> stringResource(R.string.passkey_login_action)
                                AuthenticationMethod.GOOGLE -> stringResource(R.string.google_sign_in_action)
                                AuthenticationMethod.FACEBOOK -> stringResource(R.string.facebook_login_action)
                                AuthenticationMethod.OIDC_PKCE -> stringResource(R.string.oidc_pkce_action)
                            }
                            val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                            val title = when {
                                emailMethod -> stringResource(R.string.sign_in_with_email)
                                passkeyMethod -> stringResource(R.string.sign_in_with_a_passkey)
                                else -> stringResource(R.string.continue_with_method, state.method.label())
                            }
                            if (!keyboardOpen) IdentityArtwork(signedIn = false, compact = true)
                            var showPassword by remember { mutableStateOf(false) }
                            var showRequiredFields by remember { mutableStateOf(false) }
                            Spacer(Modifier.height(if (keyboardOpen) 12.dp else 35.dp))
                            JourneyHeading(title)
                            Spacer(Modifier.height(16.dp))
                            JourneyBody(stringResource(when {
                                passkeyMethod -> R.string.choose_a_passkey_saved_for_this_app
                                emailMethod -> R.string.use_a_test_account
                                else -> R.string.provider_sign_in_configuration_required
                            }))
                            Spacer(Modifier.height(24.dp))
                            if (emailMethod) JourneyField(email, onEmail, stringResource(R.string.test_email), !busy, KeyboardType.Email,
                                imeAction = if (emailMethod) ImeAction.Next else ImeAction.Done,
                                leadingIcon = R.drawable.ic_demo_mail)
                            if (emailMethod) {
                                Spacer(Modifier.height(24.dp))
                                JourneyField(
                                    password, onPassword, stringResource(R.string.test_password), !busy, KeyboardType.Password,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    leadingIcon = R.drawable.ic_demo_lock,
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }, enabled = !busy) {
                                            Icon(painterResource(if (showPassword) R.drawable.ic_demo_eye_off else R.drawable.ic_demo_eye),
                                                contentDescription = if (showPassword) stringResource(R.string.hide_test_password) else stringResource(R.string.show_test_password))
                                        }
                                    },
                                )
                                Text(
                                    stringResource(R.string.test_account_password_requirement),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (showRequiredFields) {
                                Text(stringResource(R.string.enter_a_test_email_and_password),
                                    Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.height(if (keyboardOpen) 24.dp else if (emailMethod) 100.dp else 36.dp))
                            DemoButton(
                                stringResource(R.string.sign_in),
                                !busy && providerConfigured,
                                {
                                    showRequiredFields = emailMethod && (email.isBlank() || password.isBlank())
                                    if (!showRequiredFields) {
                                        actions.login(email.trim(), password)
                                    }
                                },
                                loading = state.loadingOperation == loginAction,
                            )
                            if (emailMethod) {
                                Spacer(Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = {
                                        showRequiredFields = email.isBlank() || password.isBlank()
                                        if (!showRequiredFields) {
                                            actions.register(email.trim(), password)
                                        }
                                    },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (state.loadingOperation == stringResource(R.string.email_registration_action)) {
                                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Text(stringResource(R.string.create_test_account), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                    DemoPage.Verify -> {
                        IdentityArtwork(signedIn = false, compact = true)
                        JourneyHeading(stringResource(R.string.verify_it_s_you))
                        JourneyBody(stringResource(R.string.enter_authenticator_code_to_continue_sign_in))
                        JourneyField(code, onCode, stringResource(R.string.demo_code), !busy, KeyboardType.NumberPassword,
                            leadingIcon = R.drawable.ic_demo_key)
                        DemoButton(stringResource(R.string.verify), !busy && code.isNotBlank(), { actions.verifyMfa(code.trim()) }, loading = state.loadingOperation == stringResource(R.string.mfa_verification_action))
                    }
                    DemoPage.SignedIn -> {
                        Spacer(Modifier.height(32.dp))
                        IdentityArtwork(signedIn = true)
                        Spacer(Modifier.height(25.dp))
                        JourneyHeading(stringResource(R.string.you_re_signed_in), hero = true)
                        Spacer(Modifier.height(78.dp))
                        DemoButton(stringResource(R.string.open_protected_profile), !busy, openProfile)
                    }
                    DemoPage.Profile -> {
                        DemoHeading(stringResource(R.string.protected_profile))
                        Text(stringResource(R.string.simulated))
                        val profile = state.protectedProfile.takeIf { state.session.canOpenProfile }
                        when {
                            profile != null -> {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                                    IdentityArtwork(signedIn = true)
                                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(profile["displayName"] ?: stringResource(R.string.demo_account), style = MaterialTheme.typography.headlineSmall)
                                        profile["email"]?.let { Text(it) }
                                    }
                                }
                                InfoBanner(stringResource(R.string.profile_unlocked), R.drawable.ic_demo_shield, positive = true)
                            }
                            state.loadingOperation == stringResource(R.string.protected_profile_action) -> DemoButton(
                                stringResource(R.string.open_protected_profile), false, actions.loadProtectedProfile, loading = true,
                            )
                            !state.session.canOpenProfile -> DemoButton(stringResource(R.string.sign_in_again), true, startDemo)
                            else -> {
                                DemoButton(stringResource(R.string.retry), true, actions.loadProtectedProfile)
                            }
                        }
                    }
                    DemoPage.Session -> {
                        JourneyHeading(stringResource(R.string.session))
                        when {
                            state.session.needsVerification -> {
                                SessionStateCard(R.drawable.demo_session_verification, stringResource(R.string.verification_needed), stringResource(R.string.finish_the_demo_verification_step_to_open_your_profile)) {
                                    DemoButton(stringResource(R.string.continue_verification), !busy, startDemo)
                                }
                            }
                            state.session.canOpenProfile -> {
                                SessionAccountCard(email.ifBlank { stringResource(R.string.test_email_placeholder) })
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DemoButton(
                                        stringResource(R.string.open_protected_profile), !busy, openProfile,
                                        loading = state.loadingOperation == stringResource(R.string.protected_profile_action),
                                    )
                                    OutlinedActionButton(
                                        stringResource(R.string.refresh_session), R.drawable.ic_demo_refresh, !busy, actions.refreshSession,
                                        loading = state.loadingOperation == stringResource(R.string.session_refresh_action),
                                    )
                                    OutlinedActionButton(
                                        stringResource(R.string.sign_out), R.drawable.ic_demo_logout, !busy, actions.logout,
                                        loading = state.loadingOperation == stringResource(R.string.logout_action),
                                    )
                                }
                            }
                            state.session.status == "expired" || state.session.status == "revoked" -> {
                                val revoked = state.session.status == "revoked"
                                SessionStateCard(
                                    if (revoked) R.drawable.demo_card_locked else R.drawable.demo_session_profile_expired,
                                    if (revoked) stringResource(R.string.session_ended) else stringResource(R.string.session_expired),
                                    if (revoked) stringResource(R.string.this_demo_session_was_revoked) else stringResource(R.string.sign_in_to_start_a_new_demo_session),
                                ) {
                                    if (!revoked) DemoButton(
                                        stringResource(R.string.refresh_session), !busy, actions.refreshSession,
                                        loading = state.loadingOperation == stringResource(R.string.session_refresh_action),
                                    )
                                    OutlinedActionButton(stringResource(R.string.sign_in_again), R.drawable.ic_demo_logout, !busy, startDemo)
                                }
                            }
                            else -> {
                                SessionStateCard(R.drawable.demo_session_locked, stringResource(R.string.you_re_signed_out), stringResource(R.string.start_a_demo_to_explore_a_simulated_session)) {
                                    DemoButton(stringResource(R.string.start_a_demo), !busy, startDemo)
                                }
                            }
                        }
                        if (state.session.canOpenProfile) {
                            SessionExperiments(
                                expanded = experimentsExpanded,
                                onExpand = { experimentsExpanded = !experimentsExpanded },
                                state = state,
                                actions = actions,
                                busy = busy,
                            )
                        }
                    }
                    DemoPage.Tools -> {
                        JourneyHeading(stringResource(R.string.developer_tools))
                        ExploreDestination(stringResource(R.string.backend_connection), R.drawable.ic_demo_code) { openPanel(DeveloperToolPanel.Backend) }
                        ExploreDestination(stringResource(R.string.feature_status), R.drawable.ic_demo_settings) { openPanel(DeveloperToolPanel.Capabilities) }
                        ExploreDestination(stringResource(R.string.event_log), R.drawable.ic_demo_activity) { openPanel(DeveloperToolPanel.Activity) }
                        ExploreDestination(stringResource(R.string.reset_demo), R.drawable.ic_demo_refresh) { openPanel(DeveloperToolPanel.Reset) }
                    }
                    DemoPage.Panel -> Unit
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun HomePreview() = IdentityLabTheme { DemoContent(DemoPage.Home) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun MethodsPreview() = IdentityLabTheme { DemoContent(DemoPage.Methods) }

@Preview(showBackground = true, widthDp = 360, fontScale = 1.4f)
@Composable
private fun SignInPreview() = IdentityLabTheme {
    DemoContent(DemoPage.SignIn, email = "learner@example.test")
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SignInLoadingPreview() = IdentityLabTheme {
    DemoContent(
        DemoPage.SignIn,
        IdentityUiState(isLoading = true, loadingOperation = stringResource(R.string.email_login_action)),
        email = "learner@example.test",
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun VerificationPreview() = IdentityLabTheme {
    DemoContent(DemoPage.Verify)
}

private val previewSession = SessionSnapshot(status = "authenticated", authenticated = true)

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SignedInPreview() = IdentityLabTheme {
    DemoContent(DemoPage.SignedIn, IdentityUiState(session = previewSession))
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ProfilePreview() = IdentityLabTheme {
    DemoContent(DemoPage.Profile, IdentityUiState(
        session = previewSession,
        protectedProfile = mapOf("displayName" to stringResource(R.string.demo_account), "email" to "learner@example.test"),
    ))
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SessionPreview() = IdentityLabTheme {
    DemoContent(DemoPage.Session, IdentityUiState(session = SessionSnapshot(status = "expired")))
}


@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ExplorePreview() = IdentityLabTheme { DemoContent(DemoPage.Explore) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ToolsPreview() = IdentityLabTheme { DemoContent(DemoPage.Tools) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun PasskeySetupPreview() = IdentityLabTheme { DemoContent(DemoPage.PasskeySetup) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ProtectAccountPreview() = IdentityLabTheme {
    DemoContent(DemoPage.ProtectAccount, IdentityUiState(session = SessionSnapshot(status = "authenticated", authenticated = true)))
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RecoveryPreview() = IdentityLabTheme { DemoContent(DemoPage.Recovery) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ManageEmailPreview() = IdentityLabTheme { DemoContent(DemoPage.ManageEmail) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ChangeEmailPreview() = IdentityLabTheme {
    DemoContent(DemoPage.ChangeEmail, IdentityUiState(demoCode = "123456"))
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun VerifyEmailPreview() = IdentityLabTheme { DemoContent(DemoPage.VerifyEmail) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun AgeAssurancePreview() = IdentityLabTheme { DemoContent(DemoPage.AgeAssurance) }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ActiveSessionPreview() = IdentityLabTheme {
    DemoContent(DemoPage.Session, IdentityUiState(session = previewSession), email = "learner@example.test")
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun VerificationSessionPreview() = IdentityLabTheme {
    DemoContent(DemoPage.Session, IdentityUiState(session = SessionSnapshot(status = "mfa_pending", requiresMfa = true)))
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RevokedSessionPreview() = IdentityLabTheme {
    DemoContent(DemoPage.Session, IdentityUiState(session = SessionSnapshot(status = "revoked")))
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SessionRefreshErrorPreview() = IdentityLabTheme {
    DemoContent(DemoPage.Session, IdentityUiState(operationFailed = true, session = SessionSnapshot(status = "expired")))
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun IdentityScreenPreview() = IdentityLabTheme {
    IdentityScreen(
        state = IdentityUiState(),
        actions = IdentityScreenCallbacks(),
        clearError = {},
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun IdentityErrorDialogPreview() = IdentityLabTheme {
    IdentityScreen(
        state = IdentityUiState(operationFailed = true, operationErrorMessage = stringResource(R.string.couldn_t_reach_the_demo_backend)),
        actions = IdentityScreenCallbacks(),
        clearError = {},
    )
}
