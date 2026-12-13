package com.example.stalzonemobile.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.stalzonemobile.R

@OptIn(ExperimentalTextApi::class)
private fun variableFont(
    resource: Int,
    weight: FontWeight,
) = Font(
    resId = resource,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val rubik =
    FontFamily(
        variableFont(R.font.rubik, FontWeight.Medium),
        variableFont(R.font.rubik, FontWeight.SemiBold),
    )

private val roboto =
    FontFamily(
        variableFont(R.font.roboto, FontWeight.Normal),
        variableFont(R.font.roboto, FontWeight.Medium),
    )

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    line: Int,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp,
)

private val heading = style(rubik, FontWeight.SemiBold, 24, 32)
private val panel = style(rubik, FontWeight.SemiBold, 22, 28)
private val section = style(rubik, FontWeight.SemiBold, 20, 28)
private val card = style(rubik, FontWeight.Medium, 16, 24)
private val label = style(roboto, FontWeight.Medium, 14, 20)
private val caption = style(roboto, FontWeight.Normal, 12, 16)

internal val Typography =
    Typography(
        displayLarge = heading,
        displayMedium = panel,
        displaySmall = panel,
        headlineLarge = heading,
        headlineMedium = panel,
        headlineSmall = section,
        titleLarge = panel,
        titleMedium = card,
        titleSmall = card,
        bodyLarge = style(roboto, FontWeight.Normal, 16, 24),
        bodyMedium = style(roboto, FontWeight.Normal, 14, 20),
        bodySmall = caption,
        labelLarge = label,
        labelMedium = label,
        labelSmall = caption,
    )
