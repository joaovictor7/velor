package app.velor.core.designsystem.component.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.amount.AmountValueField
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.balance_adjust_bank
import app.velor.core.designsystem.resources.balance_adjust_less
import app.velor.core.designsystem.resources.balance_adjust_matched
import app.velor.core.designsystem.resources.balance_adjust_more
import app.velor.core.designsystem.resources.balance_adjust_not_counted
import app.velor.core.designsystem.resources.balance_adjust_velor
import app.velor.core.designsystem.resources.ic_arrow_forward
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_out_of_calc
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.model.AmountInput
import kotlin.math.abs
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val STACK_FONT_SCALE = 1.3f
private const val STACK_ROTATION = 90f
private const val BRAND_MARK = "V"
private const val RESERVED_DIFFERENCE = 1L
private const val BANK_SIDE_WEIGHT = 1.4f
private val sideBySideMinWidth = VelorTheme.sizing.sideBySideMinWidth

/**
 * Balance adjustment of an account: the balance in Velor beside the one at the bank, which the person types in
 * [bankField], and the result under them. [differenceCents] is the bank minus Velor: null while nothing was typed,
 * zero when they match (a check), otherwise the difference with a triangle (more at the bank is green) and the note
 * that the adjustment stays out of the analyses. The space of the result is always reserved, so the card does not
 * change height when the first digit is typed. The two sides stack with large fonts or a narrow width. All the
 * amounts are in [currencyCode].
 */
@Composable
fun BalanceAdjustCard(
    modifier: Modifier = Modifier,
    bankSigla: String,
    bankLogoUrl: String? = null,
    velorCents: Long,
    differenceCents: Long?,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    bankField: @Composable (fieldModifier: Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE || maxWidth < sideBySideMinWidth
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    VelorSide(modifier = Modifier.fillMaxWidth(), cents = velorCents, currencyCode = currencyCode)
                    Arrow(modifier = Modifier.rotate(STACK_ROTATION))
                    BankSide(
                        modifier = Modifier.fillMaxWidth(),
                        sigla = bankSigla,
                        logoUrl = bankLogoUrl,
                        field = bankField,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                ) {
                    VelorSide(modifier = Modifier.weight(1f), cents = velorCents, currencyCode = currencyCode)
                    Arrow()
                    BankSide(
                        modifier = Modifier.weight(BANK_SIDE_WEIGHT),
                        sigla = bankSigla,
                        logoUrl = bankLogoUrl,
                        field = bankField,
                    )
                }
            }
            Box {
                Box(modifier = Modifier.alpha(0f).clearAndSetSemantics { }) {
                    Result(
                        differenceCents = RESERVED_DIFFERENCE,
                        stacked = stacked,
                        currencyCode = currencyCode,
                    )
                }
                if (differenceCents != null) {
                    Result(differenceCents = differenceCents, stacked = stacked, currencyCode = currencyCode)
                }
            }
        }
    }
}

@Composable
private fun VelorSide(modifier: Modifier, cents: Long, currencyCode: String) {
    val colors = VelorTheme.colors
    Column(
        modifier = modifier
            .background(colors.surface2, RoundedCornerShape(VelorTheme.radius.large))
            .padding(VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Box(
                modifier = Modifier
                    .size(VelorTheme.sizing.controlXs)
                    .background(colors.primary, RoundedCornerShape(VelorTheme.radius.small)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = BRAND_MARK, variant = TextVariant.Label, color = colors.onPrimary)
            }
            Text(text = stringResource(Res.string.balance_adjust_velor), variant = TextVariant.Label)
        }
        Box(
            modifier = Modifier.heightIn(min = VelorTheme.sizing.controlMd),
            contentAlignment = Alignment.CenterStart,
        ) {
            MoneyText(cents = cents, currencyCode = currencyCode, variant = TextVariant.Amount)
        }
    }
}

@Composable
private fun BankSide(
    modifier: Modifier,
    sigla: String,
    logoUrl: String?,
    field: @Composable (fieldModifier: Modifier) -> Unit,
) {
    Column(
        modifier = modifier
            .border(
                VelorTheme.stroke.hairline,
                VelorTheme.colors.primary,
                RoundedCornerShape(VelorTheme.radius.large),
            )
            .padding(VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Sigla(text = sigla, size = SiglaSize.Small, imageUrl = logoUrl)
            Text(text = stringResource(Res.string.balance_adjust_bank), variant = TextVariant.Label)
        }
        field(Modifier.fillMaxWidth())
    }
}

@Composable
private fun Arrow(modifier: Modifier = Modifier) {
    Icon(
        modifier = modifier.size(VelorTheme.sizing.iconSm),
        painter = painterResource(Res.drawable.ic_arrow_forward),
        contentDescription = null,
        tint = VelorTheme.colors.muted,
    )
}

@Composable
private fun Result(differenceCents: Long, stacked: Boolean, currencyCode: String) {
    if (differenceCents == 0L) {
        Matched()
        return
    }
    val amount = formatMoney(abs(differenceCents), currencyCode)
    val delta: @Composable () -> Unit = {
        DeltaLabel(
            text = amount,
            trend = if (differenceCents > 0) DeltaTrend.Up else DeltaTrend.Down,
            description = stringResource(
                if (differenceCents > 0) Res.string.balance_adjust_more else Res.string.balance_adjust_less,
                amount,
            ),
            positiveWhenUp = true,
            sensitive = true,
        )
    }
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            delta()
            NotCounted()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            delta()
            NotCounted()
        }
    }
}

@Composable
private fun NotCounted() {
    val colors = VelorTheme.colors
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = VelorTheme.sizing.iconLg)
            .background(colors.surface2, RoundedCornerShape(VelorTheme.radius.full))
            .padding(start = VelorTheme.spacing.xxs, end = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(Res.drawable.ic_out_of_calc),
            contentDescription = null,
            tint = colors.muted,
        )
        Text(
            text = stringResource(Res.string.balance_adjust_not_counted),
            variant = TextVariant.Caption,
            color = colors.ink,
        )
    }
}

@Composable
private fun Matched() {
    val color = VelorTheme.colors.flowIncome
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconMd),
            painter = painterResource(Res.drawable.ic_check),
            contentDescription = null,
            tint = color,
        )
        Text(text = stringResource(Res.string.balance_adjust_matched), variant = TextVariant.Label, color = color)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            listOf(25000L, 0L, -1500L, null).forEach { difference ->
                BalanceAdjustCard(
                    bankSigla = "nu",
                    velorCents = 120000,
                    differenceCents = difference,
                    bankField = {
                        AmountValueField(
                            modifier = it,
                            label = "Saldo no banco",
                            amount = AmountInput(magnitudeCents = 120000),
                            showCurrency = false,
                            signed = true,
                            onAmountChange = {},
                        )
                    },
                )
            }
        }
    }
}
