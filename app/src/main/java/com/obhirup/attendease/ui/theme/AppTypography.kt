package com.obhirup.attendease.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.obhirup.attendease.R

val LexendFontFamily = FontFamily(
    Font(R.font.lexend_regular, FontWeight.Normal),
    Font(R.font.lexend_medium, FontWeight.Medium),
    Font(R.font.lexend_semi_bold, FontWeight.SemiBold),
    Font(R.font.lexend_bold, FontWeight.Bold),
)

val FigtreeFontFamily = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semi_bold, FontWeight.SemiBold),
    Font(R.font.figtree_bold, FontWeight.Bold),
)

private val BaseTypography = Typography()

val AppTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = LexendFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = LexendFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = LexendFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = LexendFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = LexendFontFamily),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = LexendFontFamily),
    titleLarge = BaseTypography.titleLarge.copy(
        fontFamily = LexendFontFamily,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = BaseTypography.titleMedium.copy(
        fontFamily = LexendFontFamily,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = BaseTypography.titleSmall.copy(
        fontFamily = LexendFontFamily,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = FigtreeFontFamily),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = FigtreeFontFamily),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = FigtreeFontFamily),
    labelLarge = BaseTypography.labelLarge.copy(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = FigtreeFontFamily),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = FigtreeFontFamily),
)
