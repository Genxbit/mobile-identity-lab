package dev.mobileidentitylab.presentation.feature.explore

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.DestinationCard
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.IdentityTab
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

internal enum class ExploreJourney(
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    @StringRes val badge: Int? = null,
) {
    Passkey(R.string.set_up_a_passkey, R.drawable.ic_demo_key),
    Mfa(R.string.protect_an_account, R.drawable.ic_demo_shield_outline),
    Recovery(R.string.recover_access, R.drawable.ic_demo_recovery),
    Email(R.string.manage_your_email, R.drawable.ic_demo_mail),
    AgeAssurance(R.string.explore_age_assurance, R.drawable.ic_demo_person, R.string.text_18),
}

@Composable
internal fun ExploreScreen(chrome: DestinationChrome, onOpenJourney: (ExploreJourney) -> Unit) {
    AppScaffold(chrome, tab = IdentityTab.Explore) { modifier ->
        ExploreContent(onOpenJourney, modifier)
    }
}

@Composable
private fun ExploreContent(onOpenJourney: (ExploreJourney) -> Unit, modifier: Modifier = Modifier) {
    DemoPageLayout(modifier) {
        JourneyHeading(stringResource(R.string.explore))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ExploreJourney.entries.forEach { journey ->
                DestinationCard(
                    title = stringResource(journey.title),
                    icon = journey.icon,
                    badge = journey.badge?.let { stringResource(it) },
                    onClick = { onOpenJourney(journey) },
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ExploreScreenPreview() = IdentityLabTheme {
    ExploreContent(onOpenJourney = {})
}
