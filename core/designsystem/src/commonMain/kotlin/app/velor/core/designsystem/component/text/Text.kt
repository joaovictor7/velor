package app.velor.core.designsystem.component.text

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorColors
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.theme.VelorTypography
import androidx.compose.material3.Text as MaterialText

internal const val MIN_SHRINK_SCALE = 0.35f
internal const val NAME_SHRINK_SCALE = 0.65f
private val shrinkStep = 0.25.sp

/**
 * With [shrinkToFit] the font shrinks, down to [minShrinkScale] of its size, until the text fits in [maxLines]; what
 * still does not fit follows [overflow].
 */
@Composable
fun Text(
    modifier: Modifier = Modifier,
    text: String,
    variant: TextVariant = TextVariant.Body,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    shrinkToFit: Boolean = false,
    minShrinkScale: Float = MIN_SHRINK_SCALE,
) {
    val colors = VelorTheme.colors
    val style = variant.style(VelorTheme.typography)
    val autoSize = remember(style, shrinkToFit, minShrinkScale) {
        if (shrinkToFit && style.fontSize.isSp) shrinkAutoSize(style.fontSize, minShrinkScale) else null
    }
    MaterialText(
        modifier = modifier,
        text = if (variant == TextVariant.Kicker || variant == TextVariant.Brand) text.uppercase() else text,
        style = style,
        color = if (color == Color.Unspecified) variant.defaultColor(colors) else color,
        textAlign = textAlign,
        maxLines = maxLines,
        softWrap = !shrinkToFit,
        overflow = overflow,
        autoSize = autoSize,
    )
}

@Composable
fun Text(
    modifier: Modifier = Modifier,
    text: AnnotatedString,
    variant: TextVariant = TextVariant.Body,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val colors = VelorTheme.colors
    MaterialText(
        modifier = modifier,
        text = text,
        style = variant.style(VelorTheme.typography),
        color = if (color == Color.Unspecified) variant.defaultColor(colors) else color,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
    )
}

internal fun shrinkAutoSize(fontSize: TextUnit, minScale: Float = MIN_SHRINK_SCALE): TextAutoSize =
    TextAutoSize.StepBased(
        minFontSize = fontSize * minScale,
        maxFontSize = fontSize,
        stepSize = shrinkStep,
    )

private fun TextVariant.style(typography: VelorTypography): TextStyle = when (this) {
    TextVariant.Display -> typography.display
    TextVariant.DisplayLarge -> typography.displayLarge
    TextVariant.Headline -> typography.headline
    TextVariant.Brand -> typography.brand
    TextVariant.Title -> typography.title
    TextVariant.Subtitle -> typography.subtitle
    TextVariant.Body -> typography.body
    TextVariant.BodyMedium -> typography.bodyMedium
    TextVariant.BodySmall -> typography.bodySmall
    TextVariant.Label -> typography.label
    TextVariant.Caption -> typography.caption
    TextVariant.Kicker -> typography.kicker
    TextVariant.MonoCaption -> typography.monoCaption
    TextVariant.MonoSmall -> typography.monoSmall
    TextVariant.AmountSmall -> typography.amountSmall
    TextVariant.Amount -> typography.amount
    TextVariant.AmountMedium -> typography.amountMedium
    TextVariant.AmountLarge -> typography.amountLarge
}

private fun TextVariant.defaultColor(colors: VelorColors): Color = when (this) {
    TextVariant.Caption,
    TextVariant.Kicker,
    TextVariant.MonoCaption,
    TextVariant.MonoSmall -> colors.muted
    else -> colors.ink
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            TextVariant.entries.forEach {
                Text(text = it.name, variant = it)
            }
        }
    }
}
