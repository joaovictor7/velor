package app.velor.core.designsystem.component.hero

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.ruler.MonthRuler
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.hero_balance
import app.velor.core.designsystem.resources.hero_expense
import app.velor.core.designsystem.resources.hero_free_per_day
import app.velor.core.designsystem.resources.hero_income
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.designsystem.window.WindowWidthClass
import org.jetbrains.compose.resources.stringResource

private const val DIVIDER_ALPHA = 0.16f
private val freePerDayTopPadding = VelorTheme.spacing.md
private val headerGap = VelorTheme.spacing.xs
private val wideHeroPadding = PaddingValues(VelorTheme.spacing.xl)
private val wideHeroSpacing = VelorTheme.spacing.lg
private val wideFlowsGap = VelorTheme.spacing.xl

@Composable
fun BalanceHero(
    modifier: Modifier = Modifier,
    balanceCents: Long,
    freePerDayCents: Long,
    freePerDayHint: String,
    incomeCents: Long,
    expenseCents: Long,
    wide: Boolean = LocalWindowWidthClass.current == WindowWidthClass.Expanded,
    ruler: (@Composable () -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    if (wide) {
        HeroCard(modifier = modifier, contentPadding = wideHeroPadding, spacing = wideHeroSpacing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                HeroBalance(balanceCents = balanceCents)
                Row(horizontalArrangement = Arrangement.spacedBy(wideFlowsGap)) {
                    HeroFlow(
                        label = stringResource(Res.string.hero_income),
                        cents = incomeCents,
                        color = colors.heroIncome,
                    )
                    HeroFlow(
                        label = stringResource(Res.string.hero_expense),
                        cents = expenseCents,
                        color = colors.heroExpense,
                    )
                }
            }
            ruler?.invoke()
            HeroFreePerDay(freePerDayCents = freePerDayCents, freePerDayHint = freePerDayHint)
        }
    } else {
        HeroCard(modifier = modifier) {
            HeroBalance(balanceCents = balanceCents)
            ruler?.invoke()
            HeroFreePerDay(freePerDayCents = freePerDayCents, freePerDayHint = freePerDayHint)
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                HeroFlow(
                    modifier = Modifier.weight(1f),
                    label = stringResource(Res.string.hero_income),
                    cents = incomeCents,
                    color = colors.heroIncome,
                )
                HeroFlow(
                    modifier = Modifier.weight(1f),
                    label = stringResource(Res.string.hero_expense),
                    cents = expenseCents,
                    color = colors.heroExpense,
                )
            }
        }
    }
}

@Composable
private fun HeroBalance(balanceCents: Long) {
    val colors = VelorTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(headerGap)) {
        Text(text = stringResource(Res.string.hero_balance), variant = TextVariant.Kicker, color = colors.heroMuted)
        MoneyText(cents = balanceCents, variant = TextVariant.AmountLarge, color = colors.onHero)
    }
}

@Composable
private fun HeroFreePerDay(freePerDayCents: Long, freePerDayHint: String) {
    val colors = VelorTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Divider(color = colors.onHero.copy(alpha = DIVIDER_ALPHA))
        Column(
            modifier = Modifier.padding(top = freePerDayTopPadding),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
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
                MoneyText(cents = freePerDayCents, variant = TextVariant.AmountMedium, color = colors.onHero)
            }
            Text(text = freePerDayHint, variant = TextVariant.Caption, color = colors.heroMuted)
        }
    }
}

@Composable
private fun HeroFlow(
    modifier: Modifier = Modifier,
    label: String,
    cents: Long,
    color: Color,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
        Text(text = label, variant = TextVariant.Kicker, color = VelorTheme.colors.heroMuted)
        MoneyText(cents = cents, variant = TextVariant.Amount, color = color)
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
            freePerDayHint = "até o dia 31 · 13 dias",
            incomeCents = 2371215,
            expenseCents = 1326930,
            ruler = { PreviewRuler() },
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
                freePerDayHint = "até o dia 31 · 13 dias",
                incomeCents = 2371215,
                expenseCents = 1326930,
                ruler = { PreviewRuler() },
            )
        }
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
