package dev.mobileidentitylab.presentation.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.DestinationCard
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun DeveloperToolsScreen(
    chrome: DestinationChrome,
    onOpenPanel: (DeveloperToolPanel) -> Unit,
) {
    AppScaffold(chrome) { modifier ->
        DeveloperToolsMenu(
            onOpenPanel = onOpenPanel,
            modifier = modifier,
        )
    }
}

@Composable
private fun DeveloperToolsMenu(
    onOpenPanel: (DeveloperToolPanel) -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier) {
        JourneyHeading(stringResource(R.string.developer_tools))
        DestinationCard(stringResource(R.string.backend_connection), R.drawable.ic_demo_code) { onOpenPanel(DeveloperToolPanel.Backend) }
        DestinationCard(stringResource(R.string.feature_status), R.drawable.ic_demo_settings) { onOpenPanel(DeveloperToolPanel.Capabilities) }
        DestinationCard(stringResource(R.string.reset_demo), R.drawable.ic_demo_refresh) { onOpenPanel(DeveloperToolPanel.Reset) }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun DeveloperToolsMenuPreview() = IdentityLabTheme {
    DeveloperToolsMenu(
        onOpenPanel = { _ -> },
    )
}
