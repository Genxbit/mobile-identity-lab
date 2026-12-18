package dev.mobileidentitylab.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val materialTypography = Typography()

internal val IdentityLabTypography = Typography(
    displaySmall = materialTypography.displaySmall.copy(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold),
    headlineLarge = materialTypography.headlineLarge.copy(fontWeight = FontWeight.Bold),
    bodyLarge = materialTypography.bodyLarge.copy(fontSize = 17.sp),
    labelLarge = materialTypography.labelLarge.copy(fontSize = 15.sp),
)
