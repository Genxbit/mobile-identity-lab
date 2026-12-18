package dev.mobileidentitylab.presentation.feature.profile

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.ProtectedProfile")
internal data object ProfileRoute : AppDestination

internal fun NavGraphBuilder.profileNavigation(
    navigator: AppNavigator,
    onStartDemo: (NavBackStackEntry, SessionSnapshot) -> Unit,
) {
    composable<ProfileRoute> { entry ->
        ProtectedProfileScreen(navigator.chrome(entry), onStartDemo = { onStartDemo(entry, it) })
    }
}
