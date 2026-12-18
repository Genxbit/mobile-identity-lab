package dev.mobileidentitylab.presentation.navigation

import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.createGraph
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.presentation.feature.explore.ExploreRoute
import dev.mobileidentitylab.presentation.feature.home.HomeRoute
import dev.mobileidentitylab.presentation.feature.profile.ProfileRoute
import dev.mobileidentitylab.presentation.feature.session.SessionRoute
import dev.mobileidentitylab.presentation.feature.signin.SignInMethodsRoute
import dev.mobileidentitylab.presentation.feature.signin.SignInRoute
import dev.mobileidentitylab.presentation.feature.signin.SignedInRoute
import dev.mobileidentitylab.presentation.feature.signin.completeSignIn
import dev.mobileidentitylab.presentation.feature.tools.DeveloperPanelRoute
import dev.mobileidentitylab.presentation.feature.tools.DeveloperToolPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationTest {
    @Test
    fun completingSignInRemovesTheMethodPickerAndCredentialsFromBackStack() = onMain {
        val controller = createController()
        val navigation = AppNavigator(controller)
        navigation.open(checkNotNull(controller.currentBackStackEntry), SignInMethodsRoute)
        navigation.open(checkNotNull(controller.currentBackStackEntry), SignInRoute())
        navigation.completeSignIn(checkNotNull(controller.currentBackStackEntry))
        navigation.open(checkNotNull(controller.currentBackStackEntry), ProfileRoute)

        assertTrue(controller.popBackStack())
        assertTrue(controller.currentDestination?.hasRoute<SignedInRoute>() == true)
        assertTrue(controller.popBackStack())
        assertTrue(controller.currentDestination?.hasRoute<HomeRoute>() == true)
    }

    @Test
    fun directPasskeyEntryClearsAuthAndPreservesTheExploreDestination() = onMain {
        val controller = createController()
        val navigation = AppNavigator(controller)
        navigation.open(checkNotNull(controller.currentBackStackEntry), ExploreRoute)
        val explore = checkNotNull(controller.currentBackStackEntry)
        navigation.open(explore, SignInRoute(AuthenticationMethod.PASSKEY))
        navigation.open(explore, ProfileRoute) // A callback from a screen already left.
        assertTrue(controller.currentDestination?.hasRoute<SignInRoute>() == true)
        assertEquals(AuthenticationMethod.PASSKEY, controller.currentBackStackEntry?.toRoute<SignInRoute>()?.method)

        navigation.completeSignIn(checkNotNull(controller.currentBackStackEntry))

        assertTrue(controller.popBackStack())
        assertTrue(controller.currentDestination?.hasRoute<ExploreRoute>() == true)
    }

    @Test
    fun tabSwitchRestoresSavedStateAndIgnoresCallbacksFromThePreviousTab() = onMain {
        val controller = createController()
        val navigation = AppNavigator(controller)
        val home = checkNotNull(controller.currentBackStackEntry)
        val homeChrome = navigation.chrome(home)
        homeChrome.onSelectTab(IdentityTab.Explore)

        val explore = checkNotNull(controller.currentBackStackEntry)
        assertTrue(explore.destination.hasRoute<ExploreRoute>())
        explore.savedStateHandle["position"] = 7
        val exploreChrome = navigation.chrome(explore)
        exploreChrome.onSelectTab(IdentityTab.Explore)
        assertEquals(explore, controller.currentBackStackEntry)
        exploreChrome.onSelectTab(IdentityTab.Session)

        val session = checkNotNull(controller.currentBackStackEntry)
        assertTrue(session.destination.hasRoute<SessionRoute>())
        exploreChrome.onBack()
        homeChrome.onSelectTab(IdentityTab.Home)
        assertEquals(session, controller.currentBackStackEntry)
        navigation.chrome(session).onSelectTab(IdentityTab.Explore)

        val restored = checkNotNull(controller.currentBackStackEntry)
        assertTrue(restored.destination.hasRoute<ExploreRoute>())
        assertEquals(7, restored.savedStateHandle.get<Int>("position"))
        assertTrue(controller.popBackStack())
        assertTrue(controller.currentDestination?.hasRoute<HomeRoute>() == true)
    }

    @Test
    fun featureRoutesKeepTheirSavedNameAndDecodePanelArguments() = onMain {
        val controller = createController()
        assertEquals(
            "dev.mobileidentitylab.presentation.identity.IdentityDestination.Home",
            controller.graph.findStartDestination().route,
        )

        val navigation = AppNavigator(controller)
        navigation.open(
            checkNotNull(controller.currentBackStackEntry),
            DeveloperPanelRoute(DeveloperToolPanel.Capabilities),
        )
        assertEquals(
            DeveloperToolPanel.Capabilities,
            controller.currentBackStackEntry?.toRoute<DeveloperPanelRoute>()?.panel,
        )
    }

    private fun createController(): NavHostController {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return NavHostController(context).apply {
            setViewModelStore(ViewModelStore())
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(startDestination = HomeRoute) {
                appNavigation(AppNavigator(this@apply))
            }
        }
    }

    private fun onMain(block: () -> Unit) {
        var result: Result<Unit>? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync { result = runCatching(block) }
        checkNotNull(result).getOrThrow()
    }
}
