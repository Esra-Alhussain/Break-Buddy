package com.example.breakbuddy.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.breakbuddy.R

// Fonts from the design: Nunito (headlines, buttons, labels) + Reddit Sans (body text).
// Each .ttf is a "variable" font: one file that can draw every weight (thin → extra bold).
@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val Nunito = FontFamily(
    variableFont(R.font.nunito, FontWeight.Normal),
    variableFont(R.font.nunito, FontWeight.Bold),
    variableFont(R.font.nunito, FontWeight.ExtraBold)
)

val RedditSans = FontFamily(
    variableFont(R.font.reddit_sans, FontWeight.Normal),
    variableFont(R.font.reddit_sans, FontWeight.Medium)
)

// Text sizes from the design system, mapped to Material's style names.
val Typography = Typography(
    displayLarge = TextStyle( // display-lg
        fontFamily = Nunito, fontWeight = FontWeight.ExtraBold,
        fontSize = 48.sp, lineHeight = 54.sp, letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle( // display-lg-mobile
        fontFamily = Nunito, fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.25).sp
    ),
    headlineLarge = TextStyle( // headline-lg
        fontFamily = Nunito, fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle( // headline-md
        fontFamily = Nunito, fontWeight = FontWeight.Bold,
        fontSize = 22.sp, lineHeight = 28.sp
    ),
    titleMedium = TextStyle( // title-md
        fontFamily = Nunito, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 24.sp
    ),
    bodyLarge = TextStyle( // body-lg
        fontFamily = RedditSans, fontWeight = FontWeight.Medium,
        fontSize = 16.sp, lineHeight = 24.sp
    ),
    bodyMedium = TextStyle( // body-md
        fontFamily = RedditSans, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp
    ),
    labelLarge = TextStyle( // label-lg
        fontFamily = Nunito, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle( // label-sm
        fontFamily = Nunito, fontWeight = FontWeight.Bold,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp
    )
)
