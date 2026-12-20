package app.velor.core.designsystem.component.installment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.installment_count_description
import app.velor.core.designsystem.resources.installment_marks_description
import app.velor.core.designsystem.resources.installment_range_description
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.resources.purchase_total_before
import app.velor.core.designsystem.resources.purchase_total_label
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.formatMoney
import org.jetbrains.compose.resources.stringResource

/**
 * The installments bar with [highlighted] filled, and under it the purchase total ([totalCents] of [total]
 * installments); when [previousTotalCents] differs the old value shows struck through before it. While values are
 * hidden neither value is drawn nor read, so the change does not leak. It is read as one image, for example
 * "Parcela 7 de 12. Total da compra R$ 2.540,75, antes R$ 2.499,00".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstallmentPurchaseSummary(
    modifier: Modifier = Modifier,
    highlighted: Set<Int>,
    total: Int,
    totalCents: Long,
    previousTotalCents: Long? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    color: Color = Color.Unspecified,
) {
    val colors = VelorTheme.colors
    val hidden = LocalPrivacy.current
    val changed = previousTotalCents != null && previousTotalCents != totalCents
    val numbers = validHighlights(highlighted, total)
    val label = stringResource(Res.string.purchase_total_label)
    val spokenRange = when {
        numbers.isEmpty() -> null
        numbers.size == 1 -> stringResource(Res.string.installment_marks_description, numbers.first(), total)
        numbers.isContinuous() ->
            stringResource(Res.string.installment_range_description, numbers.first(), numbers.last(), total)
        else -> stringResource(Res.string.installment_count_description, numbers.size, total)
    }
    val spokenTotal = when {
        hidden -> "$label, ${stringResource(Res.string.money_hidden)}"
        changed -> "$label ${formatMoney(totalCents, currencyCode)}, " +
            stringResource(Res.string.purchase_total_before, formatMoney(previousTotalCents, currencyCode))
        else -> "$label ${formatMoney(totalCents, currencyCode)}"
    }
    val spoken = listOfNotNull(spokenRange, spokenTotal).joinToString(". ")
    Column(modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        Column(
            modifier = Modifier.padding(top = VelorTheme.spacing.xs, bottom = VelorTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            InstallmentRangeMarks(highlighted = highlighted, total = total, color = color)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
            ) {
                Text(
                    modifier = Modifier.padding(end = VelorTheme.spacing.xs),
                    text = label,
                    variant = TextVariant.Caption,
                    color = colors.muted,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    if (changed && !hidden) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                                    append(formatMoney(previousTotalCents, currencyCode))
                                }
                            },
                            variant = TextVariant.AmountSmall,
                            color = colors.muted,
                            maxLines = 1,
                        )
                    }
                    MoneyText(cents = totalCents, currencyCode = currencyCode, variant = TextVariant.AmountSmall)
                }
            }
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            InstallmentPurchaseSummary(highlighted = setOf(7), total = 12, totalCents = 249900)
            InstallmentPurchaseSummary(
                highlighted = setOf(7),
                total = 12,
                totalCents = 254075,
                previousTotalCents = 249900,
            )
            InstallmentPurchaseSummary(
                highlighted = (7..12).toSet(),
                total = 12,
                totalCents = 254075,
                previousTotalCents = 249900,
            )
            CompositionLocalProvider(LocalPrivacy provides true) {
                InstallmentPurchaseSummary(
                    highlighted = (7..12).toSet(),
                    total = 12,
                    totalCents = 254075,
                    previousTotalCents = 249900,
                )
            }
            InstallmentPurchaseSummary(highlighted = (20..48).toSet(), total = 48, totalCents = 1200000)
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            InstallmentPurchaseSummary(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                highlighted = (7..12).toSet(),
                total = 12,
                totalCents = 12_540_075,
                previousTotalCents = 12_499_000,
            )
        }
    }
}
