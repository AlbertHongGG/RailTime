package com.railtime.app.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.railtime.app.R

private val fontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private val outfitGoogleFont = GoogleFont("Outfit")

val OutfitFontFamily = FontFamily(
    Font(googleFont = outfitGoogleFont, fontProvider = fontProvider, weight = FontWeight.Light),
    Font(googleFont = outfitGoogleFont, fontProvider = fontProvider, weight = FontWeight.Normal),
    Font(googleFont = outfitGoogleFont, fontProvider = fontProvider, weight = FontWeight.Medium),
    Font(googleFont = outfitGoogleFont, fontProvider = fontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = outfitGoogleFont, fontProvider = fontProvider, weight = FontWeight.Bold),
    Font(googleFont = outfitGoogleFont, fontProvider = fontProvider, weight = FontWeight.ExtraBold),
    Font(googleFont = outfitGoogleFont, fontProvider = fontProvider, weight = FontWeight.Black)
)

/**
 * RailTime 排版代幣，延續 LensWise「細一階」排版精煉規範，
 * 並針對時刻表時間數字全面啟用等寬字元 (`tnum`)。
 */
object AppTypography {
    val heroTitle = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        lineHeight = 36.sp
    )

    val heroSubtitle = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.6.sp,
        lineHeight = 14.sp
    )

    val sectionHeader = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp
    )

    val sheetHeader = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.0.sp
    )

    val cardTitle = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    )

    val tileTitle = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium
    )

    val body = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    )

    val caption = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 16.sp
    )

    val badge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "tnum"
    )

    // Timetable specialized tabular figures
    val timePrimary = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum"
    )

    val timeSecondary = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    )

    val stationLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    )

    val wheelSelected = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        fontFeatureSettings = "tnum"
    )

    val wheelUnselected = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum"
    )

    val tabSelected = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )

    val tabUnselected = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal
    )

    val toastMessage = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )
}

val RailTimeMaterialTypography = Typography(
    displayLarge = AppTypography.heroTitle,
    headlineMedium = AppTypography.stationLarge,
    titleMedium = AppTypography.cardTitle,
    bodyLarge = AppTypography.tileTitle,
    bodyMedium = AppTypography.body,
    labelMedium = AppTypography.caption
)
