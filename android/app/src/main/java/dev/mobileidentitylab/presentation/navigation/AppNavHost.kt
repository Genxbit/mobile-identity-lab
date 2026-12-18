package dev.mobileidentitylab.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.feature.ageassurance.AgeAssuranceRoute
import dev.mobileidentitylab.presentation.feature.ageassurance.ageAssuranceNavigation
import dev.mobileidentitylab.presentation.feature.email.ManageEmailRoute
import dev.mobileidentitylab.presentation.feature.email.emailNavigation
import dev.mobileidentitylab.presentation.feature.explore.ExploreJourney
import dev.mobileidentitylab.presentation.feature.explore.exploreNavigation
import dev.mobileidentitylab.presentation.feature.home.HomeRoute
import dev.mobileidentitylab.presentation.feature.home.homeNavigation
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.mfa.MfaSetupRoute
import dev.mobileidentitylab.presentation.feature.mfa.mfaNavigation
import dev.mobileidentitylab.presentation.feature.passkey.PasskeySetupRoute
import dev.mobileidentitylab.presentation.feature.passkey.passkeyNavigation
import dev.mobileidentitylab.presentation.feature.profile.ProfileRoute
import dev.mobileidentitylab.presentation.feature.profile.profileNavigation
import dev.mobileidentitylab.presentation.feature.recovery.RecoveryRoute
import dev.mobileidentitylab.presentation.feature.recovery.recoveryNavigation
import dev.mobileidentitylab.presentation.feature.session.SessionRoute
import dev.mobileidentitylab.presentation.feature.session.sessionNavigation
import dev.mobileidentitylab.presentation.feature.signin.SignInRoute
import dev.mobileidentitylab.presentation.feature.signin.signInNavigation
import dev.mobileidentitylab.presentation.feature.signin.startDemoDestination
import dev.mobileidentitylab.presentation.feature.tools.developerToolsNavigation
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun AppNavHost(modifier: Modifier = Modifier) {
    val identity = activityViewModel<IdentityViewModel>()
    val navController = rememberNavController()
    val navigation = remember(navController) { AppNavigator(navController) }

    DisposableEffect(navController, identity) {
        var previous: NavDestination? = null
        val listener = NavController.OnDestinationChangedListener { _, next, _ ->
            if (previous != null && previous != next) {
                identity.clearOperationError()
            }
            previous = next
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    IdentityLabTheme {
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = modifier,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
        ) {
            appNavigation(navigation)
        }
    }
}

internal fun NavGraphBuilder.appNavigation(navigation: AppNavigator) {
    fun startDemo(source: NavBackStackEntry, session: SessionSnapshot) =
        navigation.open(source, session.startDemoDestination)

    fun openProfile(source: NavBackStackEntry) = navigation.open(source, ProfileRoute)

    homeNavigation(navigation, onStartDemo = ::startDemo)
    signInNavigation(
        navigation,
        onLeaveEmailVerification = { source -> navigation.replaceFrom(source, HomeRoute, HomeRoute) },
        onExitToSession = { source -> navigation.replaceFrom(source, SessionRoute, HomeRoute) },
        onOpenProfile = ::openProfile,
        onStartDemo = ::startDemo,
    )
    profileNavigation(navigation, onStartDemo = ::startDemo)
    exploreNavigation(navigation) { source, journey ->
        val destination = when (journey) {
            ExploreJourney.Passkey -> PasskeySetupRoute
            ExploreJourney.Mfa -> MfaSetupRoute
            ExploreJourney.Recovery -> RecoveryRoute
            ExploreJourney.Email -> ManageEmailRoute
            ExploreJourney.AgeAssurance -> AgeAssuranceRoute
        }
        navigation.open(source, destination)
    }
    passkeyNavigation(navigation) { source -> navigation.open(source, SignInRoute(AuthenticationMethod.PASSKEY)) }
    mfaNavigation(navigation)
    recoveryNavigation(navigation)
    emailNavigation(navigation)
    ageAssuranceNavigation(navigation)
    sessionNavigation(navigation, onStartDemo = ::startDemo, onOpenProfile = ::openProfile)
    developerToolsNavigation(navigation)
}
