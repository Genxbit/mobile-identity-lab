package dev.mobileidentitylab.presentation.feature.ageassurance

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.AgeAssurance")
internal data object AgeAssuranceRoute : AppDestination

internal fun NavGraphBuilder.ageAssuranceNavigation(navigator: AppNavigator) {
    composable<AgeAssuranceRoute> { entry -> AgeAssuranceScreen(navigator.chrome(entry)) }
}
