package app.velor.core.designsystem.component.hero

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import app.velor.core.designsystem.component.currency.OtherCurrencies
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.flow.FlowIcon
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.pace.PaceIndicator
import app.velor.core.designsystem.component.pace.enums.Pace
import app.velor.core.designsystem.component.progress.ProgressLine
import app.velor.core.designsystem.component.progress.enums.ProgressThickness
import app.velor.core.designsystem.component.ruler.MonthRuler
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.hero_balance
import app.velor.core.designsystem.resources.hero_expense
import app.velor.core.designsystem.resources.hero_free_per_day
import app.velor.core.designsystem.resources.hero_free_per_day_action
import app.velor.core.designsystem.resources.hero_income
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.rule.CurrencyAmount
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val DIVIDER_ALPHA = 0.16f
private const val TRACK_ALPHA = 0.1f
private val freePerDayTopPadding = VelorTheme.spacing.md
private val headerGap = VelorTheme.spacing.xs
private val wideHeroPadding = PaddingValues(VelorTheme.spacing.xl)
private val buttonSlack = VelorTheme.spacing.lg
private val heroPadding = PaddingValues(VelorTheme.spacing.lg)
private val heroButtonPadding = PaddingValues(
    start = VelorTheme.spacing.lg,
    top = VelorTheme.spacing.lg,
    end = VelorTheme.spacing.lg,
    bottom = VelorTheme.spacing.lg - buttonSlack,
)
private val wideHeroButtonPadding = PaddingValues(
    start = VelorTheme.spacing.xl,
    top = VelorTheme.spacing.xl,
    end = VelorTheme.spacing.xl,
    bottom = VelorTheme.spacing.xl - buttonSlack,
)
private val wideHeroSpacing = VelorTheme.spacing.lg
private val sideBySideMinWidth = VelorTheme.sizing.maxWidthFormNarrow * 2
private const val FLOW_CELLS = 4
private const val ICON_CELL = 0
private const val LABEL_CELL = 1
private const val TRACK_CELL = 2
private const val VALUE_CELL = 3

/**
 * Month summary on the dark hero. [incomeCents] and [expenseCents] are drawn as bars on the same scale (the larger one
 * fills the track) and stay empty while values are hidden. [pace] sits beside the free-per-day hint and is also hidden
 * with the values. With [onFreePerDayClick] the hint becomes a button (arrow, 48 touch target, read as "Livre por
 * dia, <hint>. Ver a conta") that opens `FreePerDayBreakdown`. [wide] puts the balance beside the bars only when the
 * card itself has room for both; otherwise they stay stacked. [animateEntry] makes the two bars grow when the hero
 * appears, unless values are hidden; the ruler has its own flag.
 */
@Composable
fun BalanceHero(
    modifier: Modifier = Modifier,
    balanceCents: Long,
    freePerDayCents: Long,
    freePerDayHint: String,
    incomeCents: Long,
    expenseCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    wide: Boolean = LocalWindowWidthClass.current == WindowWidthClass.Expanded,
    pace: Pace? = null,
    otherCurrencies: List<CurrencyAmount> = emptyList(),
    onOtherCurrenciesClick: (() -> Unit)? = null,
    onFreePerDayClick: (() -> Unit)? = null,
    animateEntry: Boolean = false,
    ruler: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier) {
        if (wide && maxWidth >= sideBySideMinWidth) {
            HeroCard(
                contentPadding = if (onFreePerDayClick != null) wideHeroButtonPadding else wideHeroPadding,
                spacing = wideHeroSpacing,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HeroBalance(
                        modifier = Modifier.weight(1f),
                        balanceCents = balanceCents,
                        currencyCode = currencyCode,
                        otherCurrencies = otherCurrencies,
                        onOtherCurrenciesClick = onOtherCurrenciesClick,
                    )
                    HeroFlows(
                        modifier = Modifier.width(VelorTheme.sizing.maxWidthFormNarrow),
                        incomeCents = incomeCents,
                        expenseCents = expenseCents,
                        currencyCode = currencyCode,
                        animateEntry = animateEntry,
                    )
                }
                ruler?.invoke()
                HeroFreePerDay(
                    freePerDayCents = freePerDayCents,
                    currencyCode = currencyCode,
                    freePerDayHint = freePerDayHint,
                    pace = pace,
                    onClick = onFreePerDayClick,
                )
            }
        } else {
            HeroCard(contentPadding = if (onFreePerDayClick != null) heroButtonPadding else heroPadding) {
                HeroBalance(
                    balanceCents = balanceCents,
                    currencyCode = currencyCode,
                    otherCurrencies = otherCurrencies,
                    onOtherCurrenciesClick = onOtherCurrenciesClick,
                )
                ruler?.invoke()
                HeroFlows(
                    incomeCents = incomeCents,
                    expenseCents = expenseCents,
                    currencyCode = currencyCode,
                    animateEntry = animateEntry,
                )
                HeroFreePerDay(
                    freePerDayCents = freePerDayCents,
                    currencyCode = currencyCode,
                    freePerDayHint = freePerDayHint,
                    pace = pace,
                    onClick = onFreePerDayClick,
                )
            }
        }
    }
}

@Composable
private fun HeroBalance(
    modifier: Modifier = Modifier,
    balanceCents: Long,
    currencyCode: String,
    otherCurrencies: List<CurrencyAmount>,
    onOtherCurrenciesClick: (() -> Unit)?,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(headerGap)) {
        Text(text = stringResource(Res.string.hero_balance), variant = TextVariant.Kicker, color = colors.heroMuted)
        MoneyText(
            cents = balanceCents,
            currencyCode = currencyCode,
            variant = TextVariant.AmountLarge,
            color = colors.onHero,
        )
        OtherCurrencies(amounts = otherCurrencies, onClick = onOtherCurrenciesClick)
    }
}

@Composable
private fun HeroFreePerDay(
    freePerDayCents: Long,
    currencyCode: String,
    freePerDayHint: String,
    pace: Pace?,
    onClick: (() -> Unit)?,
) {
    val colors = VelorTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Divider(color = colors.onHero.copy(alpha = DIVIDER_ALPHA))
        Column(
            modifier = Modifier.padding(top = freePerDayTopPadding),
            verticalArrangement = if (onClick != null) Arrangement.Top else Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = stringResource(Res.string.hero_free_per_day),
                    variant = TextVariant.Kicker,
                    color = colors.heroMuted,
                )
                MoneyText(
                    cents = freePerDayCents,
                    currencyCode = currencyCode,
                    variant = TextVariant.AmountMedium,
                    color = colors.onHero,
                )
            }
            if (pace != null && !LocalPrivacy.current) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PaceIndicator(pace = pace)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        FreePerDayHint(text = freePerDayHint, textAlign = TextAlign.End, onClick = onClick)
                    }
                }
            } else {
                FreePerDayHint(text = freePerDayHint, textAlign = TextAlign.Start, onClick = onClick)
            }
        }
    }
}

@Composable
private fun FreePerDayHint(text: String, textAlign: TextAlign, onClick: (() -> Unit)?) {
    val colors = VelorTheme.colors
    if (onClick == null) {
        Text(text = text, variant = TextVariant.Caption, color = colors.heroMuted, textAlign = textAlign)
        return
    }
    val spoken = stringResource(
        Res.string.hero_free_per_day_action,
        stringResource(Res.string.hero_free_per_day),
        text,
    )
    Row(
        modifier = Modifier
            .heightIn(min = VelorTheme.sizing.controlMd)
            .clip(RoundedCornerShape(VelorTheme.radius.medium))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = text,
            variant = TextVariant.Caption,
            color = colors.heroMuted,
            textAlign = textAlign,
        )
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(Res.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.heroMuted,
        )
    }
}

@Composable
private fun HeroFlows(
    modifier: Modifier = Modifier,
    incomeCents: Long,
    expenseCents: Long,
    currencyCode: String,
    animateEntry: Boolean,
) {
    val colors = VelorTheme.colors
    val peak = maxOf(incomeCents, expenseCents, 0L)
    val hidden = LocalPrivacy.current
    fun share(cents: Long): Float = if (hidden || peak == 0L) 0f else cents.coerceAtLeast(0L).toFloat() / peak
    HeroFlowTable(modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        HeroFlow(
            flow = FlowType.Income,
            label = stringResource(Res.string.hero_income),
            cents = incomeCents,
            currencyCode = currencyCode,
            fraction = share(incomeCents),
            color = colors.heroIncome,
            animateEntry = animateEntry && !hidden,
        )
        HeroFlow(
            flow = FlowType.Expense,
            label = stringResource(Res.string.hero_expense),
            cents = expenseCents,
            currencyCode = currencyCode,
            fraction = share(expenseCents),
            color = colors.heroExpense,
            animateEntry = animateEntry && !hidden,
        )
    }
}

@Composable
private fun HeroFlow(
    flow: FlowType,
    label: String,
    cents: Long,
    currencyCode: String,
    fraction: Float,
    color: Color,
    animateEntry: Boolean,
) {
    val colors = VelorTheme.colors
    FlowIcon(flow = flow, contentDescription = null, tint = color)
    Text(text = label, variant = TextVariant.Caption, color = colors.heroMuted, maxLines = 1)
    Box(modifier = Modifier.clearAndSetSemantics { }) {
        ProgressLine(
            fraction = fraction,
            thickness = ProgressThickness.Regular,
            color = color,
            trackColor = colors.onHero.copy(alpha = TRACK_ALPHA),
            animateEntry = animateEntry,
        )
    }
    MoneyText(
        cents = cents,
        currencyCode = currencyCode,
        variant = TextVariant.AmountSmall,
        color = color,
        textAlign = TextAlign.End,
    )
}

@Composable
private fun HeroFlowTable(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(modifier = modifier, content = content) { measurables, constraints ->
        val rows = measurables.chunked(FLOW_CELLS)
        val gap = VelorTheme.spacing.xs.roundToPx()
        val minTrack = VelorTheme.spacing.xxl.roundToPx()
        val icons = rows.map { it[ICON_CELL].measure(Constraints()) }
        val iconWidth = icons.maxOfOrNull { it.width } ?: 0
        val labelNatural = rows.maxOfOrNull { it[LABEL_CELL].maxIntrinsicWidth(0) } ?: 0
        val valueNatural = rows.maxOfOrNull { it[VALUE_CELL].maxIntrinsicWidth(0) } ?: 0
        val room = (constraints.maxWidth - iconWidth - gap * (FLOW_CELLS - 1) - minTrack).coerceAtLeast(0)
        val labelWidth = if (labelNatural + valueNatural <= room) labelNatural else minOf(labelNatural, room / 3)
        val valueWidth = minOf(valueNatural, room - labelWidth)
        val trackWidth = (constraints.maxWidth - iconWidth - gap * (FLOW_CELLS - 1) - labelWidth - valueWidth)
            .coerceAtLeast(0)
        val placeables = rows.mapIndexed { index, row ->
            listOf(
                icons[index],
                row[LABEL_CELL].measure(Constraints(minWidth = labelWidth, maxWidth = labelWidth)),
                row[TRACK_CELL].measure(Constraints(minWidth = trackWidth, maxWidth = trackWidth)),
                row[VALUE_CELL].measure(Constraints(minWidth = valueWidth, maxWidth = valueWidth)),
            )
        }
        val rowHeights = placeables.map { cells -> cells.maxOf { it.height } }
        val rowGap = VelorTheme.spacing.xs.roundToPx()
        val height = rowHeights.sum() + rowGap * (rowHeights.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            placeables.forEachIndexed { index, cells ->
                var x = 0
                cells.forEach { cell ->
                    cell.placeRelative(x, y + (rowHeights[index] - cell.height) / 2)
                    x += cell.width + gap
                }
                y += rowHeights[index] + rowGap
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        BalanceHero(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            wide = false,
            balanceCents = 1634025,
            freePerDayCents = 21480,
            freePerDayHint = "por 14 dias",
            incomeCents = 2371215,
            expenseCents = 1326930,
            ruler = { PreviewRuler() },
            pace = Pace.Attention,
            onFreePerDayClick = {},
        )
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Desktop", widthDp = 1280, heightDp = 360)
private fun WidePreview() {
    VelorTheme {
        WindowSizeProvider {
            BalanceHero(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                balanceCents = 1634025,
                freePerDayCents = 21480,
                freePerDayHint = "por 14 dias",
                incomeCents = 2371215,
                expenseCents = 1326930,
                ruler = { PreviewRuler() },
                pace = Pace.Calm,
                onFreePerDayClick = {},
            )
        }
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Desktop, narrow content", widthDp = 480)
private fun WideNarrowPreview() {
    VelorTheme {
        BalanceHero(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            wide = true,
            balanceCents = 12345678,
            freePerDayCents = 21480,
            freePerDayHint = "por 14 dias",
            incomeCents = 2371215,
            expenseCents = 1326930,
            otherCurrencies = listOf(CurrencyAmount("USD", 120000), CurrencyAmount("EUR", 85000)),
            ruler = { PreviewRuler() },
            pace = Pace.Calm,
        )
    }
}

@Composable
private fun PreviewRuler() {
    MonthRuler(
        days = 31,
        today = 18,
        levels = List(31) { (it % 7) / 6f },
        markedDays = setOf(5, 20, 25),
        centerLabel = "hoje · 18",
    )
}
