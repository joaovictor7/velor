package app.velor.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.schibsted_grotesk
import app.velor.core.designsystem.resources.spline_sans_mono
import org.jetbrains.compose.resources.Font

private const val TABULAR_NUMBERS = "tnum"

@Immutable
class VelorTypography(
    val sans: FontFamily = FontFamily.Default,
    val mono: FontFamily = FontFamily.Monospace,
) {
    val display = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.03).em,
    )
    val displayLarge = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.035).em,
    )
    val headline = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.03).em,
    )
    val brand = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.3.em,
    )
    val title = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.02).em,
    )
    val bodyMedium = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    )
    val subtitle = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    )
    val body = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    )
    val bodySmall = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val label = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val caption = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )
    val kicker = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.12.em,
    )
    val monoCaption = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val monoSmall = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val amountSmall = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val amount = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val amountMedium = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
    val amountLarge = TextStyle(
        fontFamily = mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.03).em,
        fontFeatureSettings = TABULAR_NUMBERS,
    )
}

@Composable
internal fun rememberVelorTypography(): VelorTypography {
    val sans = FontFamily(
        sansFont(FontWeight.Normal),
        sansFont(FontWeight.Medium),
        sansFont(FontWeight.SemiBold),
        sansFont(FontWeight.Bold),
    )
    val mono = FontFamily(
        monoFont(FontWeight.Normal),
        monoFont(FontWeight.Medium),
        monoFont(FontWeight.SemiBold),
    )
    return remember(sans, mono) { VelorTypography(sans = sans, mono = mono) }
}

@Composable
private fun sansFont(weight: FontWeight) = Font(
    resource = Res.font.schibsted_grotesk,
    weight = weight,
    variationSettings = FontVariation.Settings(weight, FontStyle.Normal),
)

@Composable
private fun monoFont(weight: FontWeight) = Font(
    resource = Res.font.spline_sans_mono,
    weight = weight,
    variationSettings = FontVariation.Settings(weight, FontStyle.Normal),
)

internal fun VelorTypography.toMaterialTypography() = Typography(
    displayLarge = display,
    displayMedium = display,
    displaySmall = display,
    headlineLarge = display,
    headlineMedium = title,
    headlineSmall = title,
    titleLarge = title,
    titleMedium = subtitle,
    titleSmall = label,
    bodyLarge = body,
    bodyMedium = bodySmall,
    bodySmall = caption,
    labelLarge = label,
    labelMedium = caption,
    labelSmall = kicker,
)
