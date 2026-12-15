package dev.mobileidentitylab.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import dev.mobileidentitylab.R

@Composable
private fun identityLabColors() = lightColorScheme(
    primary = Color(0xFF284CD5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCD5FF),
    onPrimaryContainer = Color(0xFF142D9F),
    secondaryContainer = Color(0xFFD1D8FF),
    tertiaryContainer = Color(0xFFD8F3DE),
    error = Color(0xFFD72435),
    errorContainer = Color(0xFFFCE1E1),
    background = Color(0xFFF7F5EF),
    onBackground = colorResource(R.color.identity_ink),
    surface = Color(0xFFFAF8F5),
    onSurface = colorResource(R.color.identity_ink),
    surfaceVariant = Color(0xFFE9E9F5),
    onSurfaceVariant = Color(0xFF37405E),
    outline = Color(0xFFBEBCC3),
    outlineVariant = Color(0xFFE2DEDB),
)

@Composable
fun IdentityLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = identityLabColors(),
        typography = Typography(),
        content = content,
    )
}
