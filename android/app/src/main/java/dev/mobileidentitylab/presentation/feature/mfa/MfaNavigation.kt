package dev.mobileidentitylab.presentation.feature.mfa

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.mobileidentitylab.presentation.navigation.AppDestination
import dev.mobileidentitylab.presentation.navigation.AppNavigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.ProtectAccount")
internal data object MfaSetupRoute : AppDestination

internal fun NavGraphBuilder.mfaNavigation(navigator: AppNavigator) {
    composable<MfaSetupRoute> { entry -> ProtectAccountScreen(navigator.chrome(entry)) }
}
