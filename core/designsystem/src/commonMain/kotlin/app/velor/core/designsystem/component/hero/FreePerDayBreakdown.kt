package app.velor.core.designsystem.component.hero

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.flow.FlowIcon
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.free_breakdown_bar_description
import app.velor.core.designsystem.resources.free_breakdown_divided_by
import app.velor.core.designsystem.resources.free_breakdown_note
import app.velor.core.designsystem.resources.free_breakdown_note_negative
import app.velor.core.designsystem.resources.free_breakdown_pending_expense
import app.velor.core.designsystem.resources.free_breakdown_pending_income
import app.velor.core.designsystem.resources.free_breakdown_today
import app.velor.core.designsystem.resources.hero_expense
import app.velor.core.designsystem.resources.hero_free_per_day
import app.velor.core.designsystem.resources.hero_income
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val MAX_DAY_BLOCKS = 31
private const val DENSE_DAY_BLOCKS = 24

internal fun projectedLeftoverCents(
    incomeCents: Long,
    pendingIncomeCents: Long,
    expenseCents: Long,
    pendingExpenseCents: Long,
): Long = incomeCents + pendingIncomeCents - expenseCents - pendingExpenseCents

/**
 * Content of the sheet that explains the free per day of the hero; the screen puts it in an `AdaptiveSheet` and
 * gives the title. All cents are magnitudes: the expense rows get the "−" here. The leftover is computed as income
 * plus what is still to receive minus expenses and what is still to pay, and divided by [daysLeft] (1 to 31) in the
 * bar of days. [leftoverLabel] and [lastDayLabel] are ready texts ("Sobra prevista em dezembro", "31/12"). With a
 * negative leftover the division is not drawn and the note changes; while values are hidden the bar and the usual
 * note always show, so nothing tells that the leftover is negative.
 */
@Composable
fun FreePerDayBreakdown(
    modifier: Modifier = Modifier,
    incomeCents: Long,
    pendingIncomeCents: Long,
    expenseCents: Long,
    pendingExpenseCents: Long,
    daysLeft: Int,
    freePerDayCents: Long,
    leftoverLabel: String,
    lastDayLabel: String,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
) {
    val colors = VelorTheme.colors
    val hidden = LocalPrivacy.current
    val leftoverCents = projectedLeftoverCents(incomeCents, pendingIncomeCents, expenseCents, pendingExpenseCents)
    val negative = leftoverCents < 0 && !hidden
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            BreakdownRow(FlowType.Income, stringResource(Res.string.hero_income), incomeCents, currencyCode)
            if (pendingIncomeCents != 0L) {
                BreakdownRow(
                    FlowType.Income,
                    stringResource(Res.string.free_breakdown_pending_income),
                    pendingIncomeCents,
                    currencyCode,
                )
            }
            BreakdownRow(FlowType.Expense, stringResource(Res.string.hero_expense), -expenseCents, currencyCode)
            if (pendingExpenseCents != 0L) {
                BreakdownRow(
                    FlowType.Expense,
                    stringResource(Res.string.free_breakdown_pending_expense),
                    -pendingExpenseCents,
                    currencyCode,
                )
            }
        }
        Divider()
        Row(
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Text(modifier = Modifier.weight(1f), text = leftoverLabel, variant = TextVariant.Subtitle)
            MoneyText(cents = leftoverCents, currencyCode = currencyCode, variant = TextVariant.Amount)
        }
        if (!negative) DaysBar(daysLeft = daysLeft, lastDayLabel = lastDayLabel)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface2, RoundedCornerShape(VelorTheme.radius.large))
                .padding(VelorTheme.spacing.md)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.hero_free_per_day),
                variant = TextVariant.Subtitle,
            )
            MoneyText(cents = freePerDayCents, currencyCode = currencyCode, variant = TextVariant.AmountMedium)
        }
        Text(
            text = stringResource(
                if (negative) Res.string.free_breakdown_note_negative else Res.string.free_breakdown_note,
            ),
            variant = TextVariant.Caption,
            color = colors.muted,
        )
    }
}

@Composable
private fun BreakdownRow(flow: FlowType, label: String, cents: Long, currencyCode: String) {
    val colors = VelorTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = VelorTheme.sizing.controlMd)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        FlowIcon(flow = flow, contentDescription = null)
        Text(modifier = Modifier.weight(1f), text = label, variant = TextVariant.BodyMedium)
        MoneyText(
            cents = cents,
            currencyCode = currencyCode,
            variant = TextVariant.Amount,
            showSign = true,
            color = if (flow == FlowType.Income) colors.flowIncome else colors.flowExpense,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun DaysBar(daysLeft: Int, lastDayLabel: String) {
    val colors = VelorTheme.colors
    val days = daysLeft.coerceIn(1, MAX_DAY_BLOCKS)
    val gap = if (days > DENSE_DAY_BLOCKS) VelorTheme.stroke.regular else VelorTheme.spacing.xxs
    val description = pluralStringResource(Res.plurals.free_breakdown_bar_description, days, days, lastDayLabel)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            },
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            repeat(days) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(VelorTheme.spacing.sm)
                        .background(colors.primary, RoundedCornerShape(VelorTheme.radius.tiny)),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.free_breakdown_today),
                variant = TextVariant.MonoCaption,
                color = colors.muted,
            )
            Text(
                text = pluralStringResource(Res.plurals.free_breakdown_divided_by, days, days),
                variant = TextVariant.MonoCaption,
                color = colors.ink,
            )
            Text(text = lastDayLabel, variant = TextVariant.MonoCaption, color = colors.muted)
        }
    }
}

@Composable
private fun PreviewContent(
    pendingIncomeCents: Long = 160800,
    pendingExpenseCents: Long = 206217,
    expenseCents: Long = 1033082,
    daysLeft: Int = 14,
    freePerDayCents: Long = 160181,
) {
    FreePerDayBreakdown(
        modifier = Modifier.padding(VelorTheme.spacing.md),
        incomeCents = 3321032,
        pendingIncomeCents = pendingIncomeCents,
        expenseCents = expenseCents,
        pendingExpenseCents = pendingExpenseCents,
        daysLeft = daysLeft,
        freePerDayCents = freePerDayCents,
        leftoverLabel = "Sobra prevista em dezembro",
        lastDayLabel = "31/12",
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme { PreviewContent() }
}

@Composable
@PreviewLightDark
private fun NoPendingPreview() {
    VelorTheme { PreviewContent(pendingIncomeCents = 0, pendingExpenseCents = 0) }
}

@Composable
@PreviewLightDark
private fun NegativePreview() {
    VelorTheme { PreviewContent(expenseCents = 4500000, freePerDayCents = 0) }
}

@Composable
@PreviewLightDark
private fun HiddenPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalPrivacy provides true) {
            PreviewContent(expenseCents = 4500000, freePerDayCents = 0)
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            PreviewContent(daysLeft = 31)
        }
    }
}
