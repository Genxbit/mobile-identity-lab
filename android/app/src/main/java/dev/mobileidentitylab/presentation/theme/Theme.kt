package dev.mobileidentitylab.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun IdentityLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = identityLabColors(),
        typography = IdentityLabTypography,
        content = content,
    )
}
