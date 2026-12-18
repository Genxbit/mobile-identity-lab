package dev.mobileidentitylab.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme
import kotlinx.serialization.Serializable

@Serializable
private data object Home

@Serializable
private data class Detail(val itemId: String)

@Serializable
private data object Settings

@Composable
internal fun NavigationExample(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Home, modifier = modifier) {
        composable<Home> {
            HomeScreen(
                onNavigateToDetail = { itemId ->
                    navController.navigate(Detail(itemId)) { launchSingleTop = true }
                },
                onNavigateToSettings = {
                    navController.navigate(Settings) { launchSingleTop = true }
                },
            )
        }
        composable<Detail> { backStackEntry ->
            val route = backStackEntry.toRoute<Detail>()
            DetailScreen(itemId = route.itemId, onBack = { navController.popBackStack() })
        }
        composable<Settings> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}

@Composable
private fun HomeScreen(onNavigateToDetail: (String) -> Unit, onNavigateToSettings: () -> Unit) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.home))
        Button(onClick = { onNavigateToDetail("item-42") }) {
            Text(stringResource(R.string.navigation_example_open_item))
        }
        Button(onClick = onNavigateToSettings) {
            Text(stringResource(R.string.navigation_example_settings))
        }
    }
}

@Composable
private fun DetailScreen(itemId: String, onBack: () -> Unit) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.navigation_example_item, itemId))
        Button(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}

@Composable
private fun SettingsScreen(onBack: () -> Unit) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.navigation_example_settings))
        Button(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}

@Preview(showBackground = true)
@Composable
private fun NavigationExamplePreview() = IdentityLabTheme {
    NavigationExample()
}
