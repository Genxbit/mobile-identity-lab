package dev.mobileidentitylab.presentation.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import dev.mobileidentitylab.presentation.feature.tools.DeveloperToolsRoute

internal data class DestinationChrome(
    val onBack: () -> Unit,
    val onOpenTools: () -> Unit,
    val onSelectTab: (IdentityTab) -> Unit,
)

internal class AppNavigator(private val controller: NavController) {
    fun chrome(source: NavBackStackEntry) = DestinationChrome(
        onBack = { if (isCurrent(source)) controller.popBackStack() },
        onOpenTools = { open(source, DeveloperToolsRoute) },
        onSelectTab = { selectTab(source, it) },
    )

    fun open(source: NavBackStackEntry, destination: AppDestination) {
        if (!isCurrent(source)) return
        controller.navigate(destination) { launchSingleTop = true }
    }

    fun replaceFrom(
        source: NavBackStackEntry,
        destination: AppDestination,
        checkpoint: AppDestination,
        inclusive: Boolean = false,
    ) {
        if (!isCurrent(source)) return
        controller.navigate(destination) {
            popUpTo(checkpoint) { this.inclusive = inclusive }
            launchSingleTop = true
        }
    }

    private fun selectTab(source: NavBackStackEntry, tab: IdentityTab) {
        if (!isCurrent(source) || source.destination.hasRoute(tab.route::class)) return
        controller.navigate(tab.route) {
            popUpTo(controller.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    private fun isCurrent(source: NavBackStackEntry) = controller.currentBackStackEntry == source
}
