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

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.VerifyEmail")
internal data object VerifyEmailRoute : AppDestination

@Serializable
@SerialName("dev.mobileidentitylab.presentation.identity.IdentityDestination.ChangeEmail")
internal data object ChangeEmailRoute : AppDestination

internal fun NavGraphBuilder.emailNavigation(navigator: AppNavigator) {
    composable<ManageEmailRoute> { entry ->
        ManageEmailScreen(
            chrome = navigator.chrome(entry),
            onVerifyEmail = { navigator.open(entry, VerifyEmailRoute) },
            onChangeEmail = { navigator.open(entry, ChangeEmailRoute) },
        )
    }
    composable<VerifyEmailRoute> { entry -> EmailDetailsScreen(navigator.chrome(entry), EmailMode.Verify) }
    composable<ChangeEmailRoute> { entry -> EmailDetailsScreen(navigator.chrome(entry), EmailMode.Change) }
}
