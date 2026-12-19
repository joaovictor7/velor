package app.velor.core.designsystem.component.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.card.Card
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private val cardGap = VelorTheme.spacing.md
private val headerGap = VelorTheme.spacing.sm
private val forecastTopPadding = VelorTheme.spacing.sm
private val badgeRadius = VelorTheme.radius.small
private val badgeHorizontalPadding = VelorTheme.spacing.xs
private val badgeVerticalPadding = VelorTheme.spacing.xxs

@Composable
fun AccountCard(
    modifier: Modifier = Modifier,
    sigla: String,
    name: String,
    type: String,
    badge: String? = null,
    balanceCents: Long,
    forecastLabel: String,
    forecastCents: Long,
    onClick: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    Card(modifier = modifier, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(cardGap)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(headerGap),
            ) {
                Sigla(text = sigla)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                ) {
                    Text(
                        text = name,
                        variant = TextVariant.Subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(text = type, variant = TextVariant.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (badge != null) {
                    Text(
                        modifier = Modifier
                            .background(colors.surface2, RoundedCornerShape(badgeRadius))
                            .padding(horizontal = badgeHorizontalPadding, vertical = badgeVerticalPadding),
                        text = badge,
                        variant = TextVariant.MonoSmall,
                        color = colors.accent,
                        maxLines = 1,
                    )
                }
            }
            MoneyText(cents = balanceCents, variant = TextVariant.AmountMedium)
            Column(modifier = Modifier.fillMaxWidth()) {
                Divider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = forecastTopPadding),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = forecastLabel, variant = TextVariant.BodySmall, color = colors.muted, maxLines = 1)
                    MoneyText(cents = forecastCents, type = MoneyType.Muted, variant = TextVariant.MonoCaption)
                }
            }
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
                badge = "PARCELAS DIA 1",
                balanceCents = 1245030,
                forecastLabel = "Previsto 31/12",
                forecastCents = 1102000,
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
        }
    }
}
