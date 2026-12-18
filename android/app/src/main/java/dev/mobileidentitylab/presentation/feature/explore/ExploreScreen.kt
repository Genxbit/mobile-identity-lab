package dev.mobileidentitylab.presentation.feature.explore

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.components.JourneyIcon
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.IdentityTab
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

internal enum class ExploreJourney(
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
) {
    Passkey(R.string.set_up_a_passkey, R.drawable.ic_method_key),
    Mfa(R.string.protect_an_account, R.drawable.ic_demo_shield_outline),
    Recovery(R.string.recover_access, R.drawable.ic_demo_recovery),
    Email(R.string.manage_your_email, R.drawable.ic_method_mail),
    AgeAssurance(R.string.explore_age_assurance, R.drawable.ic_age_signals),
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
        ExploreJourney.entries.forEach { journey ->
            Surface(
                onClick = { onOpenJourney(journey) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceBright,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    JourneyIcon(journey.icon, compact = true)
                    Text(stringResource(journey.title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Icon(
                        painterResource(R.drawable.ic_demo_next), null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ExploreScreenPreview() = IdentityLabTheme {
    ExploreContent(onOpenJourney = {})
}
