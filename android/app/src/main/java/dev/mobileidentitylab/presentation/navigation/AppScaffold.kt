package dev.mobileidentitylab.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.feature.explore.ExploreRoute
import dev.mobileidentitylab.presentation.feature.home.HomeRoute
import dev.mobileidentitylab.presentation.feature.session.SessionRoute
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

internal enum class IdentityTab(val route: AppDestination, val label: Int, val icon: Int) {
    Home(HomeRoute, R.string.home, R.drawable.ic_demo_home),
    Explore(ExploreRoute, R.string.explore, R.drawable.ic_demo_explore),
    Session(SessionRoute, R.string.session, R.drawable.ic_demo_session),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppScaffold(
    chrome: DestinationChrome,
    tab: IdentityTab? = null,
    busy: Boolean = false,
    showsSimulationLabel: Boolean = false,
    onBack: (() -> Unit)? = null,
    content: @Composable (Modifier) -> Unit,
) {
    val backAction = onBack ?: chrome.onBack
    val goBack: () -> Unit = { if (!busy) backAction() }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    if (tab != IdentityTab.Home) Text(
                        stringResource(R.string.identity_lab),
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                navigationIcon = {
                    if (tab == null) IconButton(onClick = goBack, enabled = !busy) {
                        Icon(painterResource(R.drawable.ic_demo_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (showsSimulationLabel) SimulationLabel()
                    if (tab != null) FilledIconButton(
                        onClick = chrome.onOpenTools,
                        enabled = !busy,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(painterResource(R.drawable.ic_demo_settings), stringResource(R.string.developer_tools))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            if (tab != null) IdentityNavigationBar(tab, enabled = !busy, onSelectTab = chrome.onSelectTab)
        },
    ) { padding ->
        content(Modifier.padding(padding))
    }
    BackHandler(enabled = busy || onBack != null, onBack = goBack)
}

@Composable
private fun IdentityNavigationBar(
    selectedTab: IdentityTab,
    enabled: Boolean,
    onSelectTab: (IdentityTab) -> Unit,
) {
    val colors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        unselectedIconColor = MaterialTheme.colorScheme.onSurface,
        unselectedTextColor = MaterialTheme.colorScheme.onSurface,
    )
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            IdentityTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val icon = if (selected && tab == IdentityTab.Home) R.drawable.ic_demo_home_filled else tab.icon
                NavigationBarItem(
                    selected = selected,
                    enabled = enabled,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(painterResource(icon), contentDescription = null) },
                    label = { Text(stringResource(tab.label)) },
                    colors = colors,
                )
            }
        }
    }
}

@Composable
private fun SimulationLabel() {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
        Text(
            stringResource(R.string.simulated),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun AppScaffoldPreview() = IdentityLabTheme {
    AppScaffold(
        chrome = DestinationChrome(onBack = {}, onOpenTools = {}, onSelectTab = {}),
        tab = IdentityTab.Home,
    ) { padding ->
        Text(stringResource(R.string.home), modifier = padding.padding(16.dp))
    }
}
