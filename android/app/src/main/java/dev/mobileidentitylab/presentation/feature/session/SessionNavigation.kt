package dev.mobileidentitylab.presentation.feature.session

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.Session")
internal data object SessionRoute : AppDestination

internal fun NavGraphBuilder.sessionNavigation(
    navigator: AppNavigator,
    onStartDemo: (NavBackStackEntry, SessionSnapshot) -> Unit,
    onOpenProfile: (NavBackStackEntry) -> Unit,
) {
    composable<SessionRoute> { entry ->
        SessionScreen(
            chrome = navigator.chrome(entry),
            onStartDemo = { onStartDemo(entry, it) },
            onOpenProfile = { onOpenProfile(entry) },
        )
    }
}
