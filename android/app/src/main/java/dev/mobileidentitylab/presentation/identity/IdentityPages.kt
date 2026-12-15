package dev.mobileidentitylab.presentation.identity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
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
    prepareVerification: () -> Unit = {},
    startDemo: () -> Unit = {},
    continueWithMethod: () -> Unit = {},
    openProfile: () -> Unit = {},
    openConnectionSettings: () -> Unit = {},
    openPanel: (DeveloperToolPanel) -> Unit = {},
    openExplorePage: (DemoPage) -> Unit = {},
    openPasskeySetup: () -> Unit = {},
    signInWithPasskey: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var demoEmail by rememberSaveable(page) { mutableStateOf("") }
    var demoCode by rememberSaveable(page) { mutableStateOf("") }
    var ageSignal by rememberSaveable { mutableStateOf("16-17") }
    var recoveryStarted by rememberSaveable(page) { mutableStateOf(false) }
    var verificationStarted by rememberSaveable(page) { mutableStateOf(false) }
    var experimentsExpanded by rememberSaveable { mutableStateOf(false) }
    var retryAction by remember { mutableStateOf<() -> Unit>({}) }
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
                            ExploreDestination(stringResource(R.string.explore_age_signals), R.drawable.ic_demo_person, ageSignals = true) { openExplorePage(DemoPage.AgeSignals) }
                        }
                    }
                    DemoPage.PasskeySetup -> {
                        JourneyHeading(stringResource(R.string.set_up_a_passkey))
                        FeatureHero(R.drawable.ic_demo_key, stringResource(R.string.use_a_demo_passkey_with_a_test_account))
                        TestEmailField(email, onEmail, !busy, leadingIcon = R.drawable.ic_demo_mail)
                        if (state.demoPasskeyEmail.equals(email.trim(), ignoreCase = true)) {
                            InfoBanner(stringResource(R.string.demo_passkey_created_you_can_now_try_signing_in_with_it), R.drawable.ic_demo_shield, positive = true)
                            DemoButton(stringResource(R.string.try_passkey_sign_in), !busy && !state.session.canOpenProfile, signInWithPasskey)
                            if (state.session.canOpenProfile) Text(stringResource(R.string.sign_out_of_your_current_demo_session_to_try_this_passkey))
                        } else {
                            DemoButton(stringResource(R.string.create_demo_passkey), !busy && email.isNotBlank()) { actions.registerPasskey(email.trim()) }
                        }
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (state.operationFailed) DemoError(stringResource(R.string.couldn_t_create_a_demo_passkey_try_again), openConnectionSettings)
                    }
                    DemoPage.ProtectAccount -> {
                        JourneyHeading(stringResource(R.string.protect_your_account))
                        FeatureHero(R.drawable.ic_demo_shield_outline, stringResource(R.string.add_a_verification_step_to_your_demo_sign_in))
                        DemoButton(if (state.requireMfa) stringResource(R.string.continue_to_sign_in) else stringResource(R.string.set_up_demo_verification), !busy) {
                            if (!state.requireMfa) actions.setRequireMfa(true)
                            openExplorePage(DemoPage.Methods)
                        }
                        if (state.requireMfa) {
                            TextButton(
                                onClick = { actions.setRequireMfa(false) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.turn_off_demo_verification)) }
                        }
                    }
                    DemoPage.Recovery -> {
                        JourneyHeading(if (recoveryStarted) stringResource(R.string.finish_account_recovery) else stringResource(R.string.recover_access))
                        if (!recoveryStarted) {
                            JourneyField(demoEmail, { demoEmail = it }, stringResource(R.string.test_email), !busy, KeyboardType.Email,
                                leadingIcon = R.drawable.ic_demo_mail)
                            DemoButton(stringResource(R.string.start_demo_recovery), !busy && demoEmail.isNotBlank()) {
                                recoveryStarted = true
                                actions.startAccountRecovery(demoEmail.trim())
                            }
                            CenterNote(stringResource(R.string.no_email_will_be_sent))
                        } else {
                            JourneyBody(stringResource(R.string.use_the_code_shown_in_this_demo))
                            state.demoCode?.let { DemoCodeCard(it) }
                            JourneyField(demoCode, { demoCode = it }, stringResource(R.string.demo_code), !busy, KeyboardType.Number,
                                leadingIcon = R.drawable.ic_demo_key)
                            DemoButton(stringResource(R.string.confirm_recovery), !busy && demoCode.isNotBlank()) {
                                actions.completeAccountRecovery(demoEmail.trim(), demoCode.trim())
                            }
                        }
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (state.operationFailed) {
                            DemoError(stringResource(R.string.couldn_t_complete_recovery_check_the_details_and_try_again), openConnectionSettings)
                            if (recoveryStarted) OutlinedButton(
                                onClick = { actions.startAccountRecovery(demoEmail.trim()) }, enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.try_recovery_again)) }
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
                            DemoButton(stringResource(R.string.start_demo_email_verification), !busy) {
                                verificationStarted = true
                                actions.startEmailVerification()
                            }
                        } else {
                            state.demoCode?.let { DemoCodeCard(it) }
                            JourneyField(demoCode, { demoCode = it }, stringResource(R.string.demo_code), !busy, KeyboardType.Number,
                                leadingIcon = R.drawable.ic_demo_key)
                            DemoButton(stringResource(R.string.verify_email), !busy && demoCode.isNotBlank()) { actions.verifyEmail(demoCode.trim()) }
                        }
                        CenterNote(stringResource(R.string.no_email_will_be_sent))
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (state.operationFailed) DemoError(stringResource(R.string.couldn_t_verify_the_demo_email_try_again), openConnectionSettings)
                    }
                    DemoPage.ChangeEmail -> {
                        JourneyHeading(stringResource(R.string.change_demo_email))
                        Text(stringResource(R.string.new_test_email), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        JourneyField(demoEmail, { demoEmail = it }, stringResource(R.string.new_email_placeholder), !busy,
                            KeyboardType.Email, leadingIcon = R.drawable.ic_demo_mail)
                        DemoButton(stringResource(R.string.request_email_change), !busy && demoEmail.isNotBlank()) { actions.requestEmailChange(demoEmail.trim()) }
                        if (state.demoCode != null) {
                            JourneyBody(stringResource(R.string.confirm_the_change_with_the_demo_code))
                            DemoCodeCard(state.demoCode)
                            JourneyField(demoCode, { demoCode = it }, stringResource(R.string.demo_code), !busy, KeyboardType.Number,
                                leadingIcon = R.drawable.ic_demo_key)
                            DemoButton(stringResource(R.string.confirm_email_change), !busy && demoCode.isNotBlank()) { actions.verifyEmail(demoCode.trim()) }
                        }
                        CenterNote(stringResource(R.string.no_email_will_be_sent))
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (state.operationFailed) DemoError(stringResource(R.string.couldn_t_change_the_demo_email_try_again), openConnectionSettings)
                    }
                    DemoPage.AgeSignals -> {
                        JourneyHeading(stringResource(R.string.explore_age_signals))
                        AgeSignalPicker(ageSignal, { ageSignal = it })
                        DemoButton(stringResource(R.string.run_demo), !busy) { actions.testAgeAssurance(ageSignal) }
                        InfoBanner(stringResource(R.string.no_age_decision_was_made), R.drawable.ic_demo_info)
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (state.operationFailed) DemoError(stringResource(R.string.couldn_t_run_the_age_signal_demo), openConnectionSettings)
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
                        if (state.operationFailed && state.method != AuthenticationMethod.OIDC_PKCE) {
                            IdentityArtwork(signedIn = false, compact = true)
                            JourneyHeading(stringResource(R.string.couldn_t_reach_the_demo_backend))
                            JourneyBody(stringResource(R.string.check_the_connection_and_try_again))
                            Spacer(Modifier.height(20.dp))
                            DemoButton(stringResource(R.string.retry), !busy, retryAction)
                            OutlinedActionButton(stringResource(R.string.connection_settings), R.drawable.ic_demo_settings, !busy, openConnectionSettings)
                        } else if (state.method == AuthenticationMethod.OIDC_PKCE) {
                            DemoHeading(stringResource(R.string.external_sign_in))
                            Text(stringResource(R.string.not_configured))
                            Text(stringResource(R.string.this_demo_needs_an_external_authorization_server_to_try_oidc))
                        } else {
                            val emailMethod = state.method == AuthenticationMethod.EMAIL_PASSWORD
                            val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                            val title = if (emailMethod) stringResource(R.string.sign_in_with_email) else stringResource(R.string.continue_with_method, state.method.label())
                            if (!keyboardOpen) IdentityArtwork(signedIn = false, compact = true)
                            var showPassword by remember { mutableStateOf(false) }
                            var showRequiredFields by remember { mutableStateOf(false) }
                            Spacer(Modifier.height(if (keyboardOpen) 12.dp else 35.dp))
                            JourneyHeading(title)
                            Spacer(Modifier.height(16.dp))
                            JourneyBody(stringResource(R.string.use_a_test_account))
                            if (state.method == AuthenticationMethod.GOOGLE) {
                                SettingToggle(
                                    title = stringResource(R.string.nonce_validation),
                                    description = stringResource(R.string.check_the_demo_google_sign_in_nonce),
                                    checked = state.validateNonce,
                                    onCheckedChange = actions.setValidateNonce,
                                )
                            }
                            Spacer(Modifier.height(24.dp))
                            JourneyField(email, onEmail, stringResource(R.string.test_email), !busy, KeyboardType.Email,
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
                            }
                            if (showRequiredFields) {
                                Text(if (emailMethod) stringResource(R.string.enter_a_test_email_and_password) else stringResource(R.string.enter_a_test_email),
                                    Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.height(if (keyboardOpen) 24.dp else if (emailMethod) 100.dp else 36.dp))
                            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp))
                            DemoButton(
                                if (busy) stringResource(R.string.please_wait) else stringResource(R.string.sign_in),
                                !busy,
                            ) {
                                showRequiredFields = email.isBlank() || (emailMethod && password.isBlank())
                                if (!showRequiredFields) {
                                    retryAction = { actions.login(email.trim(), password) }
                                    retryAction()
                                }
                            }
                            if (emailMethod) {
                                Spacer(Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = {
                                        showRequiredFields = email.isBlank() || password.isBlank()
                                        if (!showRequiredFields) {
                                            retryAction = { actions.register(email.trim(), password) }
                                            retryAction()
                                        }
                                    },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                                ) {
                                    Text(stringResource(R.string.create_test_account), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (state.method == AuthenticationMethod.PASSKEY) {
                                TextButton(onClick = { actions.registerPasskey(email.trim()) }, enabled = !busy && email.isNotBlank()) {
                                    Text(stringResource(R.string.set_up_a_demo_passkey))
                                }
                                if (state.demoPasskeyEmail.equals(email.trim(), ignoreCase = true)) {
                                    Text(stringResource(R.string.demo_passkey_set_up_you_can_now_sign_in))
                                }
                            }
                        }
                    }
                    DemoPage.Verify -> {
                        IdentityArtwork(signedIn = false, compact = true)
                        JourneyHeading(stringResource(R.string.verify_it_s_you))
                        JourneyBody(stringResource(R.string.enter_the_demo_code_to_continue_the_sign_in))
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        val demoCode = state.verificationCode
                        JourneyField(code, onCode, stringResource(R.string.demo_code), !busy, KeyboardType.NumberPassword,
                            leadingIcon = R.drawable.ic_demo_key)
                        if (demoCode != null) DemoCodeCard(demoCode)
                        DemoButton(stringResource(R.string.verify), !busy && code.isNotBlank()) { actions.verifyMfa(code.trim()) }
                        OutlinedButton(
                            onClick = prepareVerification, enabled = !busy,
                            shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant),
                        ) { Text(stringResource(R.string.get_demo_code), fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                        if (state.operationFailed) {
                            DemoError(stringResource(R.string.couldn_t_verify_the_code_check_it_and_try_again), openConnectionSettings)
                        }
                    }
                    DemoPage.SignedIn -> {
                        Spacer(Modifier.height(32.dp))
                        IdentityArtwork(signedIn = true)
                        Spacer(Modifier.height(25.dp))
                        JourneyHeading(stringResource(R.string.you_re_signed_in), hero = true)
                        Spacer(Modifier.height(78.dp))
                        DemoButton(stringResource(R.string.open_protected_profile), !busy, openProfile)
                        Spacer(Modifier.height(40.dp))
                        HowItWorked(stringResource(R.string.the_demo_backend_created_a_simulated_session), label = stringResource(R.string.under_the_hood))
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
                                HowItWorked(stringResource(R.string.the_app_requested_get_api_v1_profile_using_the_simulated_bac))
                            }
                            busy -> LinearProgressIndicator(Modifier.fillMaxWidth())
                            !state.session.canOpenProfile -> DemoButton(stringResource(R.string.sign_in_again), true, startDemo)
                            else -> {
                                DemoError(stringResource(R.string.couldn_t_open_the_protected_profile_try_again), openConnectionSettings)
                                DemoButton(stringResource(R.string.retry), true, actions.loadProtectedProfile)
                            }
                        }
                    }
                    DemoPage.Session -> {
                        JourneyHeading(stringResource(R.string.session))
                        if (state.operationFailed && state.session.status == "expired") {
                            FailureBanner(stringResource(R.string.couldn_t_refresh_session))
                            Image(
                                painterResource(R.drawable.demo_session_error), contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(190.dp),
                            )
                            JourneyBody(stringResource(R.string.check_your_connection_and_try_again))
                            DemoButton(stringResource(R.string.retry_refresh), !busy, actions.refreshSession)
                            OutlinedActionButton(stringResource(R.string.connection_settings), R.drawable.ic_demo_settings, !busy, openConnectionSettings)
                        } else when {
                            state.session.needsVerification -> {
                                SessionStateCard(R.drawable.demo_session_verification, stringResource(R.string.verification_needed), stringResource(R.string.finish_the_demo_verification_step_to_open_your_profile)) {
                                    DemoButton(stringResource(R.string.continue_verification), !busy, startDemo)
                                }
                            }
                            state.session.canOpenProfile -> {
                                SessionAccountCard(email.ifBlank { stringResource(R.string.test_email_placeholder) })
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DemoButton(stringResource(R.string.open_protected_profile), !busy, openProfile)
                                    OutlinedActionButton(stringResource(R.string.refresh_session), R.drawable.ic_demo_refresh, !busy, actions.refreshSession)
                                    OutlinedActionButton(stringResource(R.string.sign_out), R.drawable.ic_demo_logout, !busy, actions.logout)
                                }
                            }
                            state.session.status == "expired" || state.session.status == "revoked" -> {
                                val revoked = state.session.status == "revoked"
                                SessionStateCard(
                                    if (revoked) R.drawable.demo_card_locked else R.drawable.demo_session_profile_expired,
                                    if (revoked) stringResource(R.string.session_ended) else stringResource(R.string.session_expired),
                                    if (revoked) stringResource(R.string.this_demo_session_was_revoked) else stringResource(R.string.sign_in_to_start_a_new_demo_session),
                                ) {
                                    if (!revoked) DemoButton(stringResource(R.string.refresh_session), !busy, actions.refreshSession)
                                    OutlinedActionButton(stringResource(R.string.sign_in_again), R.drawable.ic_demo_logout, !busy, startDemo)
                                }
                            }
                            else -> {
                                SessionStateCard(R.drawable.demo_session_locked, stringResource(R.string.you_re_signed_out), stringResource(R.string.start_a_demo_to_explore_a_simulated_session)) {
                                    DemoButton(stringResource(R.string.start_a_demo), !busy, startDemo)
                                }
                            }
                        }
                        if (state.session.canOpenProfile && !(state.operationFailed && state.session.status == "expired")) {
                            SessionExperiments(
                                expanded = experimentsExpanded,
                                onExpand = { experimentsExpanded = !experimentsExpanded },
                                state = state,
                                actions = actions,
                                busy = busy,
                            )
                        }
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (state.operationFailed && state.session.status != "expired") DemoError(stringResource(R.string.couldn_t_complete_the_session_action_try_again), openConnectionSettings)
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
    DemoContent(DemoPage.SignIn, IdentityUiState(operationFailed = true), email = "learner@example.test")
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SignInLoadingPreview() = IdentityLabTheme {
    DemoContent(DemoPage.SignIn, IdentityUiState(isLoading = true), email = "learner@example.test")
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun VerificationPreview() = IdentityLabTheme {
    DemoContent(DemoPage.Verify, IdentityUiState(verificationCode = "123456"))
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
private fun ProtectAccountPreview() = IdentityLabTheme { DemoContent(DemoPage.ProtectAccount) }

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
private fun AgeSignalsPreview() = IdentityLabTheme { DemoContent(DemoPage.AgeSignals) }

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
        prepareVerification = {},
        clearError = {},
    )
}
