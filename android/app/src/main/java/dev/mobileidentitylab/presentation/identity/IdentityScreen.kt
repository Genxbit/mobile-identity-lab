package dev.mobileidentitylab.presentation.identity

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.sp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

internal enum class DemoPage {
    Home, Explore, Methods, SignIn, Verify, SignedIn, Profile, Session, Tools, Panel,
    PasskeySetup, ProtectAccount, Recovery, ManageEmail, ChangeEmail, VerifyEmail, AgeSignals,
}

internal val SessionSnapshot.needsVerification
    get() = requiresMfa || status == "mfa_pending"

internal val SessionSnapshot.needsEmailVerification
    get() = status == "email_verification_required"

internal val SessionSnapshot.canOpenProfile
    get() = authenticated && !needsVerification

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun IdentityScreen(
    state: IdentityUiState,
    actions: IdentityScreenCallbacks,
    prepareVerification: () -> Unit,
    clearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableStateOf(DemoPage.Home) }
    var toolsReturn by rememberSaveable { mutableStateOf(DemoPage.Home) }
    var panelReturn by rememberSaveable { mutableStateOf(DemoPage.Tools) }
    var panel by rememberSaveable { mutableStateOf(DeveloperToolPanel.Backend) }
    var profileReturn by rememberSaveable { mutableStateOf(DemoPage.SignIn) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    val shownPage = if (page == DemoPage.SignIn) {
        when {
            state.session.needsEmailVerification -> DemoPage.VerifyEmail
            state.session.needsVerification -> DemoPage.Verify
            state.session.canOpenProfile -> DemoPage.SignedIn
            else -> DemoPage.SignIn
        }
    } else page

    LaunchedEffect(shownPage) {
        if (shownPage != DemoPage.SignIn) password = ""
        if (shownPage != DemoPage.Verify) code = ""
    }

    fun goTo(destination: DemoPage) {
        clearError()
        page = destination
    }

    fun openPanel(selection: DeveloperToolPanel) {
        panel = selection
        panelReturn = page
        goTo(DemoPage.Panel)
    }

    fun goBack() {
        if (state.isLoading) return
        goTo(when (shownPage) {
            DemoPage.Profile -> profileReturn
            DemoPage.Methods, DemoPage.Explore, DemoPage.Session -> DemoPage.Home
            DemoPage.Panel -> panelReturn
            DemoPage.ChangeEmail -> DemoPage.ManageEmail
            DemoPage.VerifyEmail -> if (state.session.needsEmailVerification) DemoPage.Home else DemoPage.ManageEmail
            DemoPage.PasskeySetup, DemoPage.ProtectAccount, DemoPage.Recovery,
            DemoPage.ManageEmail, DemoPage.AgeSignals -> DemoPage.Explore
            DemoPage.SignIn -> DemoPage.Methods
            DemoPage.Verify, DemoPage.SignedIn -> DemoPage.Session
            DemoPage.Tools -> toolsReturn
            DemoPage.Home -> DemoPage.Home
        })
    }

    BackHandler(enabled = page != DemoPage.Home) { goBack() }

    IdentityLabTheme {
        val root = shownPage in setOf(DemoPage.Home, DemoPage.Explore, DemoPage.Session)
        val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
        Scaffold(
            modifier = modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(stringResource(R.string.identity_lab), fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
                    },
                    navigationIcon = {
                        if (!root) IconButton(onClick = ::goBack, enabled = !state.isLoading) {
                            Icon(painterResource(R.drawable.ic_demo_back), contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = {
                        if (shownPage in setOf(
                                DemoPage.SignedIn, DemoPage.Profile,
                                DemoPage.ProtectAccount, DemoPage.Recovery, DemoPage.ManageEmail,
                                DemoPage.ChangeEmail, DemoPage.VerifyEmail, DemoPage.AgeSignals,
                            )) {
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                                Text(stringResource(R.string.simulated), Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        if (root) IconButton(
                            enabled = !state.isLoading,
                            onClick = {
                                toolsReturn = page
                                goTo(DemoPage.Tools)
                            },
                        ) { Icon(painterResource(R.drawable.ic_demo_settings), contentDescription = stringResource(R.string.developer_tools)) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                    ),
                    scrollBehavior = topBarScrollBehavior,
                )
            },
            bottomBar = {
                if (root) Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = page == DemoPage.Home, onClick = { goTo(DemoPage.Home) },
                        icon = { Icon(painterResource(if (page == DemoPage.Home) R.drawable.ic_demo_home_filled else R.drawable.ic_demo_home), contentDescription = null) },
                        colors = demoNavigationColors(),
                        label = { Text(stringResource(R.string.home)) },
                    )
                    NavigationBarItem(
                        selected = page == DemoPage.Explore, onClick = { goTo(DemoPage.Explore) },
                        icon = { Icon(painterResource(R.drawable.ic_demo_explore), contentDescription = null) },
                        colors = demoNavigationColors(),
                        label = { Text(stringResource(R.string.explore)) },
                    )
                    NavigationBarItem(
                        selected = page == DemoPage.Session, onClick = { goTo(DemoPage.Session) },
                        icon = { Icon(painterResource(R.drawable.ic_demo_session), contentDescription = null) },
                        colors = demoNavigationColors(),
                        label = { Text(stringResource(R.string.session)) },
                    )
                    }
                }
            },
        ) { padding ->
            if (shownPage == DemoPage.Panel) {
                key(panel) { DeveloperToolsScreen(panel, state, actions, Modifier.padding(padding)) }
            } else {
                DemoContent(
                    page = shownPage,
                    state = state,
                    email = email,
                    password = password,
                    code = code,
                    onEmail = { email = it },
                    onPassword = { password = it },
                    onCode = { code = it },
                    actions = actions,
                    prepareVerification = prepareVerification,
                    startDemo = {
                        goTo(if (state.session.canOpenProfile || state.session.needsVerification) DemoPage.SignIn else DemoPage.Methods)
                    },
                    continueWithMethod = { goTo(DemoPage.SignIn) },
                    openProfile = {
                        profileReturn = page
                        goTo(DemoPage.Profile)
                        actions.loadProtectedProfile()
                    },
                    openPanel = ::openPanel,
                    openExplorePage = ::goTo,
                    openPasskeySetup = { goTo(DemoPage.PasskeySetup) },
                    signInWithPasskey = {
                        actions.selectMethod(AuthenticationMethod.PASSKEY)
                        goTo(DemoPage.SignIn)
                    },
                    modifier = Modifier.padding(padding),
                )
            }
        }
        if (state.operationFailed) AlertDialog(
            onDismissRequest = clearError,
            title = { Text(stringResource(R.string.error_dialog_title)) },
            text = {
                Text(
                    state.operationErrorMessage ?: stringResource(R.string.operation_failed_dialog_message),
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = clearError, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}
