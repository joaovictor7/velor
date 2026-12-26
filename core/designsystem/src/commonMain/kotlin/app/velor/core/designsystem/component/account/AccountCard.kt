package app.velor.core.designsystem.component.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.card.Card
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.AccountKind
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val cardGap = VelorTheme.spacing.md
private val headerGap = VelorTheme.spacing.sm
private val forecastTopPadding = VelorTheme.spacing.sm
private val badgeRadius = VelorTheme.radius.small
private val badgeHorizontalPadding = VelorTheme.spacing.xs
private val badgeVerticalPadding = VelorTheme.spacing.xxs
private const val SIGLA = "sigla"
private const val NAME = "name"
private const val TYPE = "type"
private const val BADGE = "badge"
private const val MONEY = "money"
private const val TREND = "trend"
private const val WEIGHT = "weight"
private const val FORECAST = "forecast"

/**
 * Account summary card. [badge] is the short text in the corner; [badgeDescription], when set, is what a screen reader
 * says in its place, and [badgeIcon] is drawn before the text. The forecast shows only when it differs from the
 * balance.
 */
@Composable
fun AccountCard(
    modifier: Modifier = Modifier,
    sigla: String,
    logoUrl: String? = null,
    name: String,
    type: String,
    badge: String? = null,
    badgeDescription: String? = null,
    badgeIcon: DrawableResource? = null,
    balanceCents: Long,
    forecastLabel: String,
    forecastCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    typeIcon: (@Composable () -> Unit)? = null,
    weight: AccountWeight? = null,
    trend: AccountTrend? = null,
    unsent: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    Card(modifier = modifier.unsentState(unsent), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(cardGap)) {
            CardHeader(
                sigla = { UnsentBadge(unsent = unsent) { Sigla(text = sigla, imageUrl = logoUrl) } },
                name = {
                    Text(text = name, variant = TextVariant.Subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                type = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                    ) {
                        typeIcon?.invoke()
                        Text(
                            text = type,
                            variant = TextVariant.Caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                badge = badge?.let { label ->
                    {
                        Row(
                            modifier = Modifier
                                .then(
                                    if (badgeDescription == null) {
                                        Modifier
                                    } else {
                                        Modifier.clearAndSetSemantics { contentDescription = badgeDescription }
                                    },
                                )
                                .background(colors.surface2, RoundedCornerShape(badgeRadius))
                                .padding(horizontal = badgeHorizontalPadding, vertical = badgeVerticalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                        ) {
                            if (badgeIcon != null) {
                                Icon(
                                    modifier = Modifier.size(VelorTheme.sizing.iconSm),
                                    painter = painterResource(badgeIcon),
                                    contentDescription = null,
                                    tint = colors.accent,
                                )
                            }
                            Text(text = label, variant = TextVariant.MonoSmall, color = colors.accent, maxLines = 1)
                        }
                    }
                },
            )
            CardBody(
                money = { slot ->
                    MoneyText(
                        modifier = slot,
                        cents = balanceCents,
                        currencyCode = currencyCode,
                        variant = TextVariant.AmountMedium,
                    )
                },
                trend = trend?.let { change ->
                    { slot ->
                        DeltaLabel(
                            modifier = slot,
                            text = change.text,
                            trend = change.trend,
                            description = change.description,
                            positiveWhenUp = true,
                            sensitive = true,
                        )
                    }
                },
                weight = weight?.let { value -> { slot -> AccountWeightBar(modifier = slot, weight = value) } },
                forecast = if (forecastCents == balanceCents) {
                    null
                } else {
                    { slot ->
                        Column(modifier = slot) {
                            Divider()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = forecastTopPadding),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = forecastLabel,
                                    variant = TextVariant.BodySmall,
                                    color = colors.muted,
                                    maxLines = 1,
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
                },
            )
        }
    }
}

@Composable
private fun CardHeader(
    sigla: @Composable () -> Unit,
    name: @Composable () -> Unit,
    type: @Composable () -> Unit,
    badge: (@Composable () -> Unit)?,
) {
    val spacing = VelorTheme.spacing
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Box(Modifier.layoutId(SIGLA)) { sigla() }
            Box(Modifier.layoutId(NAME)) { name() }
            Box(Modifier.layoutId(TYPE)) { type() }
            if (badge != null) Box(Modifier.layoutId(BADGE)) { badge() }
        },
    ) { measurables, constraints ->
        val byId = measurables.associateBy { it.layoutId }
        val gap = headerGap.roundToPx()
        val lineGap = spacing.xxs.roundToPx()
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val siglaP = byId.getValue(SIGLA).measure(loose)
        val badgeP = byId[BADGE]?.measure(loose)
        val nameM = byId.getValue(NAME)
        val nameWidth = nameM.maxIntrinsicWidth(Constraints.Infinity)
        val inline = badgeP == null || siglaP.width + gap + nameWidth + gap + badgeP.width <= width
        val badgeSpace = if (inline && badgeP != null) badgeP.width + gap else 0
        val textLoose = loose.copy(maxWidth = (width - siglaP.width - gap - badgeSpace).coerceAtLeast(0))
        val nameP = nameM.measure(textLoose)
        val typeP = byId.getValue(TYPE).measure(textLoose)
        val textHeight = nameP.height + lineGap + typeP.height
        val rowHeight = maxOf(siglaP.height, textHeight, if (inline) badgeP?.height ?: 0 else 0)
        val below = badgeP != null && !inline
        val height = rowHeight + if (below) lineGap + badgeP.height else 0
        layout(width, height) {
            val textX = siglaP.width + gap
            val textY = (rowHeight - textHeight) / 2
            siglaP.placeRelative(0, (rowHeight - siglaP.height) / 2)
            nameP.placeRelative(textX, textY)
            typeP.placeRelative(textX, textY + nameP.height + lineGap)
            if (badgeP != null) {
                if (inline) {
                    badgeP.placeRelative(width - badgeP.width, (rowHeight - badgeP.height) / 2)
                } else {
                    badgeP.placeRelative(textX, rowHeight + lineGap)
                }
            }
        }
    }
}

@Composable
private fun CardBody(
    money: @Composable (Modifier) -> Unit,
    trend: (@Composable (Modifier) -> Unit)?,
    weight: (@Composable (Modifier) -> Unit)?,
    forecast: (@Composable (Modifier) -> Unit)?,
) {
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            money(Modifier.layoutId(MONEY))
            trend?.invoke(Modifier.layoutId(TREND))
            weight?.invoke(Modifier.fillMaxWidth().layoutId(WEIGHT))
            forecast?.invoke(Modifier.fillMaxWidth().layoutId(FORECAST))
        },
    ) { measurables, constraints ->
        val byId = measurables.associateBy { it.layoutId }
        val gap = headerGap.roundToPx()
        val block = cardGap.roundToPx()
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val moneyM = byId.getValue(MONEY)
        val trendP = byId[TREND]?.measure(loose)
        val inline = trendP == null || moneyM.maxIntrinsicWidth(Constraints.Infinity) + gap + trendP.width <= width
        val besideTrend = if (inline && trendP != null) trendP.width + gap else 0
        val moneyP = moneyM.measure(loose.copy(maxWidth = (width - besideTrend).coerceAtLeast(0)))
        val weightP = byId[WEIGHT]?.measure(loose)
        val forecastP = byId[FORECAST]?.measure(loose.copy(minWidth = width, maxWidth = width))
        val moneyRow = if (inline && trendP != null) maxOf(moneyP.height, trendP.height) else moneyP.height
        val belowTrend = if (inline) null else trendP
        val heights = listOf(moneyRow, weightP?.height ?: 0, forecastP?.height ?: 0)
        val height = heights.filter { it > 0 }.sum() + block * (heights.count { it > 0 } - 1) +
            if (belowTrend != null) gap + belowTrend.height else 0
        layout(width, height) {
            moneyP.placeRelative(0, moneyRow - moneyP.height)
            if (inline && trendP != null) trendP.placeRelative(width - trendP.width, moneyRow - trendP.height)
            var y = moneyRow
            if (weightP != null && weightP.height > 0) {
                y += block
                weightP.placeRelative(0, y)
                y += weightP.height
            }
            if (forecastP != null) {
                y += block
                forecastP.placeRelative(0, y)
                y += forecastP.height
            }
            if (belowTrend != null) belowTrend.placeRelative(0, y + gap)
        }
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
            AccountCard(
                sigla = "nu",
                name = "Nubank",
                type = "Conta corrente",
                badge = "fecha dia 25",
                badgeDescription = "Fatura fecha no dia 25",
                badgeIcon = Res.drawable.ic_invoice,
                balanceCents = 1245030,
                forecastLabel = "Previsto 31/12",
                forecastCents = 1102000,
                typeIcon = { AccountTypeIcon(kind = AccountKind.CHECKING) },
                weight = AccountWeight(fraction = 0.62f, label = "62%", description = "62% do total"),
                trend = AccountTrend(text = "R$ 1.430,30", trend = DeltaTrend.Down),
                onClick = { },
            )
            AccountCard(
                sigla = "in",
                name = "Inter",
                type = "Cartão de crédito",
                balanceCents = -48210,
                forecastLabel = "Previsto 31/12",
                forecastCents = -120300,
            )
            AccountCard(
                sigla = "wi",
                name = "Wise",
                type = "Conta global",
                balanceCents = 123456789,
                forecastLabel = "Previsto 31/12",
                forecastCents = 98765432,
                currencyCode = "CHF",
            )
            AccountCard(
                sigla = "re",
                name = "Revolut",
                type = "Conta global",
                balanceCents = 250000,
                forecastLabel = "Previsto 31/12",
                forecastCents = 230000,
                currencyCode = "EUR",
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun HiddenPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalPrivacy provides true) {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                AccountCard(
                    sigla = "nu",
                    name = "Nubank",
                    type = "Conta corrente",
                    badge = "fecha dia 25",
                    badgeIcon = Res.drawable.ic_invoice,
                    balanceCents = 1245030,
                    forecastLabel = "Previsto 31/12",
                    forecastCents = 1102000,
                    typeIcon = { AccountTypeIcon(kind = AccountKind.CHECKING) },
                    weight = AccountWeight(fraction = 0.62f, label = "62%", description = "62% do total"),
                    trend = AccountTrend(text = "R$ 1.430,30", trend = DeltaTrend.Down),
                )
            }
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            Column(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                AccountCard(
                    sigla = "nu",
                    name = "Nubank Roxinho",
                    type = "Conta corrente",
                    badge = "fecha dia 25",
                    badgeIcon = Res.drawable.ic_invoice,
                    balanceCents = 1245030,
                    forecastLabel = "Previsto 31/12",
                    forecastCents = 1102000,
                    typeIcon = { AccountTypeIcon(kind = AccountKind.CHECKING) },
                    weight = AccountWeight(fraction = 0.62f, label = "62%", description = "62% do total"),
                    trend = AccountTrend(text = "R$ 1.430,30", trend = DeltaTrend.Down),
                )
            }
        }
    }
}
