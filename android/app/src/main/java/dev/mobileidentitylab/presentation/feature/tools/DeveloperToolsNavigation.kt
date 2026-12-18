package dev.mobileidentitylab.presentation.feature.tools

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.DeveloperTools")
internal data object DeveloperToolsRoute : AppDestination

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.DeveloperPanel")
internal data class DeveloperPanelRoute(val panel: DeveloperToolPanel) : AppDestination

@Serializable
internal enum class DeveloperToolPanel(val titleRes: Int) {
    Backend(R.string.backend_connection),
    Capabilities(R.string.feature_status),
    Reset(R.string.reset_demo),
}

internal fun NavGraphBuilder.developerToolsNavigation(navigator: AppNavigator) {
    composable<DeveloperToolsRoute> { entry ->
        DeveloperToolsScreen(navigator.chrome(entry)) { panel ->
            navigator.open(entry, DeveloperPanelRoute(panel))
        }
    }
    composable<DeveloperPanelRoute> { entry ->
        DeveloperPanelScreen(navigator.chrome(entry), entry.toRoute<DeveloperPanelRoute>().panel)
    }
}
