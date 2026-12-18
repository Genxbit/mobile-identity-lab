package dev.mobileidentitylab.presentation.feature.home

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.Home")
internal data object HomeRoute : AppDestination

internal fun NavGraphBuilder.homeNavigation(
    navigator: AppNavigator,
    onStartDemo: (NavBackStackEntry, SessionSnapshot) -> Unit,
) {
    composable<HomeRoute> { entry ->
        HomeScreen(navigator.chrome(entry), onStartDemo = { onStartDemo(entry, it) })
    }
}
