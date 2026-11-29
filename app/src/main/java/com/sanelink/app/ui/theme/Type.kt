package com.sanelink.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sanelink.app.R

/**
 * Google Sans Flex Variable Font.
 *
 * Utilizes the official variable font axes:
 * - `wght` (Weight: 100 - 1000)
 * - `wdth` (Width: 25 - 151, enables expressive horizontal stretching)
 * - `ROND` (Roundness: 0 - 100, enables soft friendly rounded terminals)
 * - `opsz` (Optical Size: 6 - 144)
 */
val GoogleSans = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Light,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(300),
            FontVariation.width(100f)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.width(100f)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.width(100f)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.width(102f)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.width(105f)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(800),
            FontVariation.width(108f)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Black,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(900),
            FontVariation.width(112f)
        )
    )
)

/**
 * Material 3 Expressive Extended Display Font.
 * Stretches width (115% - 125%) with rounded terminals for high-emphasis headlines.
 */
val GoogleSansExpressive = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(750),
            FontVariation.width(115f),
            FontVariation.Setting("ROND", 100f)
        )
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Black,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(900),
            FontVariation.width(120f),
            FontVariation.Setting("ROND", 100f)
        )
    )
)

/**
 * Creates a dynamic Google Sans Flex font family with custom weight (100-1000),
 * width stretch (25-151), roundness (0-100), and optical size (opsz: 6-144).
 */
fun googleSansFlex(
    weight: Int = 1000,
    width: Float = 151f,
    roundness: Float = 10f,
    opticalSize: Float = 24f
): FontFamily = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.width(width),
            FontVariation.Setting("ROND", roundness),
            FontVariation.Setting("opsz", opticalSize)
        )
    )
)

/** The app's display voice: heavy, wide and fully round. Headlines and verdict words. */
val DisplayFont = googleSansFlex(weight = 900, width = 120f, roundness = 100f, opticalSize = 36f)

/** [DisplayFont] a touch wider and set for large sizes: every big number. */
val DisplayNumberFont = googleSansFlex(weight = 900, width = 125f, roundness = 100f, opticalSize = 48f)

val GoogleSansCode = FontFamily(
    Font(R.font.google_sans_code, FontWeight.Normal),
    Font(R.font.google_sans_code, FontWeight.Medium),
    Font(R.font.google_sans_code, FontWeight.SemiBold),
    Font(R.font.google_sans_code, FontWeight.Bold)
)

val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = GoogleSansExpressive,
        fontWeight = FontWeight.Black,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontFamily = GoogleSansExpressive,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = GoogleSansExpressive,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.1).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    displayLargeEmphasized = EmphasizedTypography.displayLarge,
    displayMediumEmphasized = EmphasizedTypography.displayMedium,
    displaySmallEmphasized = EmphasizedTypography.displaySmall,
    headlineLargeEmphasized = EmphasizedTypography.headlineLarge,
    headlineMediumEmphasized = EmphasizedTypography.headlineMedium,
    headlineSmallEmphasized = EmphasizedTypography.headlineSmall,
    titleLargeEmphasized = EmphasizedTypography.titleLarge,
    titleMediumEmphasized = EmphasizedTypography.titleMedium,
    titleSmallEmphasized = EmphasizedTypography.titleSmall,
    bodyLargeEmphasized = EmphasizedTypography.bodyLarge,
    bodyMediumEmphasized = EmphasizedTypography.bodyMedium,
    bodySmallEmphasized = EmphasizedTypography.bodySmall,
    labelLargeEmphasized = EmphasizedTypography.labelLarge,
    labelMediumEmphasized = EmphasizedTypography.labelMedium,
    labelSmallEmphasized = EmphasizedTypography.labelSmall
)

/**
 * Material 3 Expressive Emphasized Typography Styles.
 * Introduces the 15 emphasized type roles from the M3 Expressive type system,
 * utilizing Google Sans Flex variable weight, width stretch, and optical sizing.
 */
object EmphasizedTypography {
    val displayLarge = TextStyle(
        fontFamily = GoogleSansExpressive,
        fontWeight = FontWeight(950),
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    )
    val displayMedium = TextStyle(
        fontFamily = GoogleSansExpressive,
        fontWeight = FontWeight(900),
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    )
    val displaySmall = TextStyle(
        fontFamily = GoogleSansExpressive,
        fontWeight = FontWeight(900),
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    )
    val headlineLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight(900),
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.2).sp
    )
    val headlineMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight(800),
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.1).sp
    )
    val headlineSmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight(800),
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    )
    val titleLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight(800),
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    )
    val titleMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    )
    val titleSmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    )
    val bodyLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
    val bodyMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    )
    val bodySmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )
    val labelLarge = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    )
    val labelMedium = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    val labelSmall = TextStyle(
        fontFamily = GoogleSans,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
}
