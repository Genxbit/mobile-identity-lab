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

    fun finishFlowAtHome(source: NavBackStackEntry, graph: AppDestination) {
        if (!isCurrent(source)) return
        controller.popBackStack(graph, inclusive = true)
        controller.currentBackStackEntry?.let { selectTab(it, IdentityTab.Home) }
    }

    private fun selectTab(source: NavBackStackEntry, tab: IdentityTab) {
        if (!isCurrent(source) || source.destination.hasRoute(tab.route::class)) return
        if (tab == IdentityTab.Home) {
            // Home stays at the root. Restoring it can reopen the tab just saved above it.
            controller.popBackStack(tab.route, inclusive = false, saveState = true)
            return
        }
        controller.navigate(tab.route) {
            popUpTo(controller.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    private fun isCurrent(source: NavBackStackEntry) = controller.currentBackStackEntry == source
}
