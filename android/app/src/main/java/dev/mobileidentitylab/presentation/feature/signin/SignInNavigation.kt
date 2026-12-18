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
import dev.mobileidentitylab.presentation.feature.profile.ProfileRoute
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.AuthGraph")
internal data object AuthGraph : AppDestination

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
}

internal fun AppNavigator.completeSignIn(source: NavBackStackEntry) =
    finishFlowAtHome(source, AuthGraph)

internal val SessionSnapshot.startDemoDestination: AppDestination
    get() = when {
        canOpenProfile -> ProfileRoute
        needsEmailVerification || needsVerification -> SignInRoute()
        else -> SignInMethodsRoute
    }
