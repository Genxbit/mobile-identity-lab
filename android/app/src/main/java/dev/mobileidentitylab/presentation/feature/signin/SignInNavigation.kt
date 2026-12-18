package dev.mobileidentitylab.presentation.feature.signin

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.feature.identity.needsEmailVerification
import dev.mobileidentitylab.presentation.feature.identity.needsVerification
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.AuthGraph")
internal data object AuthGraph : AppDestination

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.SignedIn")
internal data object SignedInRoute : AppDestination

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.SignInMethods")
internal data object SignInMethodsRoute : AppDestination

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.SignIn")
internal data class SignInRoute(val method: AuthenticationMethod = AuthenticationMethod.EMAIL_PASSWORD) : AppDestination

internal fun NavGraphBuilder.signInNavigation(
    navigator: AppNavigator,
    onLeaveEmailVerification: (NavBackStackEntry) -> Unit,
    onExitToSession: (NavBackStackEntry) -> Unit,
    onOpenProfile: (NavBackStackEntry) -> Unit,
    onStartDemo: (NavBackStackEntry, SessionSnapshot) -> Unit,
) {
    navigation<AuthGraph>(startDestination = SignInMethodsRoute) {
        composable<SignInMethodsRoute> { entry ->
            SignInMethodsScreen(navigator.chrome(entry)) { method ->
                navigator.open(entry, SignInRoute(method))
            }
        }
        composable<SignInRoute> { entry ->
            SignInScreen(
                chrome = navigator.chrome(entry),
                onLeaveEmailVerification = { onLeaveEmailVerification(entry) },
                onLeaveAuthenticator = { onExitToSession(entry) },
                onSignedIn = { navigator.completeSignIn(entry) },
            )
        }
    }

    composable<SignedInRoute> { entry ->
        SignedInScreen(
            chrome = navigator.chrome(entry),
            onLeave = { onExitToSession(entry) },
            onOpenProfile = { onOpenProfile(entry) },
            onStartDemo = { onStartDemo(entry, it) },
        )
    }
}

internal fun AppNavigator.completeSignIn(source: NavBackStackEntry) =
    replaceFrom(source, SignedInRoute, AuthGraph, inclusive = true)

internal val SessionSnapshot.startDemoDestination: AppDestination
    get() = if (needsEmailVerification || needsVerification || canOpenProfile) {
        SignInRoute()
    } else {
        SignInMethodsRoute
    }
