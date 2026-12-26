package app.velor.core.designsystem.component.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.AccountKind

private val rowHorizontalPadding = VelorTheme.spacing.xxs
private val rowVerticalPadding = VelorTheme.spacing.sm
private val textGap = VelorTheme.spacing.xxs

/** Account in a list. The forecast shows only when it differs from the balance. */
@Composable
fun AccountRow(
    modifier: Modifier = Modifier,
    sigla: String,
    logoUrl: String? = null,
    name: String,
    type: String? = null,
    balanceCents: Long,
    forecastLabel: String,
    forecastCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    typeIcon: (@Composable () -> Unit)? = null,
    weight: AccountWeight? = null,
    trend: AccountTrend? = null,
    unsent: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(VelorTheme.radius.small)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .pointerInteraction(shape = shape)
                .clickable(role = Role.Button, onClick = onClick)
                .unsentState(unsent)
                .defaultMinSize(minHeight = VelorTheme.sizing.controlLg)
                .padding(horizontal = rowHorizontalPadding, vertical = rowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            UnsentBadge(unsent = unsent) { Sigla(text = sigla, imageUrl = logoUrl) }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(textGap)) {
                        Text(
                            text = name,
                            variant = TextVariant.BodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!type.isNullOrBlank()) {
                            Text(
                                text = type,
                                variant = TextVariant.Caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(textGap)) {
                        MoneyText(cents = balanceCents, currencyCode = currencyCode, variant = TextVariant.AmountSmall)
                        if (forecastCents != balanceCents) {
                            Row(horizontalArrangement = Arrangement.spacedBy(textGap)) {
                                Text(
                                    text = forecastLabel,
                                    variant = TextVariant.MonoCaption,
                                    color = VelorTheme.colors.muted,
                                )
                                MoneyText(
                                    cents = forecastCents,
                                    currencyCode = currencyCode,
                                    type = MoneyType.Muted,
                                    variant = TextVariant.MonoCaption,
                                )
                            }
                        }
                    }
                }
                if (typeIcon != null || weight != null || trend != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
                    ) {
                        typeIcon?.invoke()
                        Box(modifier = Modifier.weight(1f)) {
                            if (weight != null) AccountWeightBar(weight = weight)
                        }
                        if (trend != null) {
                            DeltaLabel(
                                text = trend.text,
                                trend = trend.trend,
                                description = trend.description,
                                positiveWhenUp = true,
                                sensitive = true,
                            )
                        }
                    }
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
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            AccountRow(
                sigla = "nu",
                name = "Nubank",
                type = "Conta corrente",
                balanceCents = 1245030,
                forecastLabel = "prev.",
                forecastCents = 1102000,
                onClick = { },
            )
            AccountRow(
                sigla = "in",
                name = "Inter",
                type = null,
                balanceCents = 320000,
                forecastLabel = "prev.",
                forecastCents = 280000,
                typeIcon = { AccountTypeIcon(kind = AccountKind.INVESTMENT) },
                weight = AccountWeight(fraction = 0.18f, label = "18%", description = "18% do total"),
                trend = AccountTrend(text = "R$ 400,00", trend = DeltaTrend.Down),
                unsent = true,
                onClick = { },
            )
            AccountRow(
                sigla = "wi",
                name = "Wise",
                balanceCents = 123456789,
                forecastLabel = "prev.",
                forecastCents = 98765432,
                currencyCode = "CHF",
                onClick = { },
            )
        }
    }
}
