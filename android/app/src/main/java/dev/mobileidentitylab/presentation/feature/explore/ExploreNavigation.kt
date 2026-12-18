package dev.mobileidentitylab.presentation.feature.explore

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.Explore")
internal data object ExploreRoute : AppDestination

internal fun NavGraphBuilder.exploreNavigation(
    navigator: AppNavigator,
    onOpenJourney: (NavBackStackEntry, ExploreJourney) -> Unit,
) {
    composable<ExploreRoute> { entry ->
        ExploreScreen(navigator.chrome(entry)) { journey -> onOpenJourney(entry, journey) }
    }
}
