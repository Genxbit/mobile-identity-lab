package dev.mobileidentitylab.presentation.feature.recovery

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.Recovery")
internal data object RecoveryRoute : AppDestination

internal fun NavGraphBuilder.recoveryNavigation(navigator: AppNavigator) {
    composable<RecoveryRoute> { entry -> RecoveryScreen(navigator.chrome(entry)) }
}
