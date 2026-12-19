package app.velor.core.designsystem.component.text

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorColors
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.theme.VelorTypography
import androidx.compose.material3.Text as MaterialText

@Composable
fun Text(
    modifier: Modifier = Modifier,
    text: String,
    variant: TextVariant = TextVariant.Body,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val colors = VelorTheme.colors
    MaterialText(
        modifier = modifier,
        text = if (variant == TextVariant.Kicker || variant == TextVariant.Brand) text.uppercase() else text,
        style = variant.style(VelorTheme.typography),
        color = if (color == Color.Unspecified) variant.defaultColor(colors) else color,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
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
