package dev.mobileidentitylab.presentation.feature.passkey

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.PasskeySetup")
internal data object PasskeySetupRoute : AppDestination

internal fun NavGraphBuilder.passkeyNavigation(
    navigator: AppNavigator,
    onPasskeySignIn: (NavBackStackEntry) -> Unit,
) {
    composable<PasskeySetupRoute> { entry ->
        PasskeySetupScreen(navigator.chrome(entry), onPasskeySignIn = { onPasskeySignIn(entry) })
    }
}
