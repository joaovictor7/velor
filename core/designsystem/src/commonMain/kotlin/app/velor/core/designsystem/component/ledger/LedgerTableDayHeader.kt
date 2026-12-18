package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_today_marker
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private val dayHeaderHeight = VelorTheme.sizing.controlSm
private val dayHeaderGap = VelorTheme.spacing.sm
private val markerRadius = VelorTheme.radius.small
private val markerHorizontalPadding = VelorTheme.spacing.xs
private val markerVerticalPadding = VelorTheme.spacing.xxs

/** Day separator of the ledger table; opaque so it can be used in a `stickyHeader`. */
@Composable
fun LedgerTableDayHeader(
    modifier: Modifier = Modifier,
    label: String,
    today: Boolean = false,
    totalCents: Long? = null,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(if (today) colors.surface2 else colors.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(dayHeaderHeight)
                .padding(horizontal = tableRowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dayHeaderGap),
        ) {
            MaterialText(
                text = label.uppercase(),
                style = VelorTheme.typography.monoCaption.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.06.em,
                ),
                color = if (today) colors.ink else colors.muted,
                maxLines = 1,
            )
            if (today) {
                MaterialText(
                    modifier = Modifier
                        .background(colors.primary, RoundedCornerShape(markerRadius))
                        .padding(horizontal = markerHorizontalPadding, vertical = markerVerticalPadding),
                    text = stringResource(Res.string.ledger_today_marker).uppercase(),
                    style = VelorTheme.typography.monoSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.12.em,
                    ),
                    color = colors.onPrimary,
                    maxLines = 1,
                )
            }
            Box(modifier = Modifier.weight(1f))
            if (totalCents != null) {
                MoneyText(
                    cents = totalCents,
                    type = MoneyType.Muted,
                    variant = TextVariant.MonoCaption,
                    showSign = true,
                )
            }
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            LedgerTableDayHeader(label = "Sex 18 dez", today = true, totalCents = -39792)
            LedgerTableDayHeader(label = "Qui 17 dez", totalCents = 450000)
        }
    }
}
