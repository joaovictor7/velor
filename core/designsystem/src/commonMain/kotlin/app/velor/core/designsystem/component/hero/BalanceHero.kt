package app.velor.core.designsystem.component.hero

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.ruler.MonthRuler
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.hero_balance
import app.velor.core.designsystem.resources.hero_expense
import app.velor.core.designsystem.resources.hero_free_per_day
import app.velor.core.designsystem.resources.hero_income
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private const val DIVIDER_ALPHA = 0.16f
private val freePerDayTopPadding = 14.dp
private val headerGap = 6.dp

@Composable
fun BalanceHero(
    modifier: Modifier = Modifier,
    balanceCents: Long,
    freePerDayCents: Long,
    freePerDayHint: String,
    incomeCents: Long,
    expenseCents: Long,
    ruler: (@Composable () -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    HeroCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(headerGap)) {
            Text(text = stringResource(Res.string.hero_balance), variant = TextVariant.Kicker, color = colors.heroMuted)
            MoneyText(cents = balanceCents, variant = TextVariant.AmountLarge, color = colors.onHero)
        }
        ruler?.invoke()
        Column(modifier = Modifier.fillMaxWidth()) {
            Divider(color = colors.onHero.copy(alpha = DIVIDER_ALPHA))
            Column(
                modifier = Modifier.padding(top = freePerDayTopPadding),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.tiny),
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
        Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.medium)) {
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

@Composable
private fun HeroFlow(
    modifier: Modifier,
    label: String,
    cents: Long,
    color: Color,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.tiny)) {
        Text(text = label, variant = TextVariant.Kicker, color = VelorTheme.colors.heroMuted)
        MoneyText(cents = cents, variant = TextVariant.Amount, color = color)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        BalanceHero(
            modifier = Modifier.padding(VelorTheme.spacing.semiLarge),
            balanceCents = 1634025,
            freePerDayCents = 21480,
            freePerDayHint = "até o dia 31 · 13 dias",
            incomeCents = 2371215,
            expenseCents = 1326930,
            ruler = {
                MonthRuler(
                    days = 31,
                    today = 18,
                    levels = List(31) { (it % 7) / 6f },
                    markedDays = setOf(5, 20, 25),
                    centerLabel = "hoje · 18",
                )
            },
        )
    }
}
