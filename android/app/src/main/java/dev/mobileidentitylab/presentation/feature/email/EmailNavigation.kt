package dev.mobileidentitylab.presentation.feature.email

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.ManageEmail")
internal data object ManageEmailRoute : AppDestination

internal fun NavGraphBuilder.emailNavigation(navigator: AppNavigator) {
    composable<ManageEmailRoute> { entry ->
        EmailDetailsScreen(navigator.chrome(entry), EmailMode.Change)
    }
}
