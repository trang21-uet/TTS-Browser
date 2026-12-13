package com.trangnx.ttsbrowser.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.trangnx.ttsbrowser.R

/** UI sans: buttons, labels, lists, navigation. Only 400 and 700 are bundled; 500 renders as 400. */
val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
)

private fun variable(res: Int, weight: Int) = VariableResourceFont(res, FontWeight(weight))

/** Reading serif: story text and the large page/book titles. One variable file covers every weight. */
val Literata = FontFamily(
    variable(R.font.literata_variable, 400),
    variable(R.font.literata_variable, 500),
    variable(R.font.literata_variable, 600),
    variable(R.font.literata_variable, 700),
)

/** Alternative reading serif offered in the reader's font picker. */
val Lora = FontFamily(
    variable(R.font.lora_variable, 400),
    variable(R.font.lora_variable, 700),
)

private val base = Typography()

private fun TextStyle.serif(weight: FontWeight = FontWeight.SemiBold) = copy(fontFamily = Literata, fontWeight = weight)
private fun TextStyle.sans() = copy(fontFamily = BeVietnamPro)

/**
 * Display, headline and titleLarge are Literata (screen titles such as "Thư viện", book titles),
 * headline and title SemiBold; everything a finger touches or scans (titleMedium down) is Be Vietnam
 * Pro. labelLarge (buttons, field labels, group headings) is Bold. Sizes follow M3.
 */
internal val ZenPaperTypography = Typography(
    displayLarge = base.displayLarge.serif(FontWeight.Normal),
    displayMedium = base.displayMedium.serif(FontWeight.Normal),
    displaySmall = base.displaySmall.serif(FontWeight.Normal),
    headlineLarge = base.headlineLarge.serif(),
    headlineMedium = base.headlineMedium.serif(),
    headlineSmall = base.headlineSmall.serif(),
    titleLarge = base.titleLarge.serif(),
    titleMedium = base.titleMedium.sans(),
    titleSmall = base.titleSmall.sans(),
    bodyLarge = base.bodyLarge.sans(),
    bodyMedium = base.bodyMedium.sans(),
    bodySmall = base.bodySmall.sans(),
    labelLarge = base.labelLarge.sans().copy(fontWeight = FontWeight.Bold),
    labelMedium = base.labelMedium.sans(),
    labelSmall = base.labelSmall.sans().copy(letterSpacing = 0.2.sp),
)
