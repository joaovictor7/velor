package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.StatusBadge
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.flow.FlowIcon
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.CategoryIcon

private val textGap = VelorTheme.spacing.xxs
private val flowIconSize = VelorTheme.sizing.iconXl

@Composable
fun LedgerRowContent(
    modifier: Modifier = Modifier,
    sigla: String,
    icon: CategoryIcon? = null,
    title: String,
    amountCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    amountType: MoneyType = MoneyType.Neutral,
    status: StatusType? = null,
    note: String? = null,
    noteColor: Color = Color.Unspecified,
    showSign: Boolean = true,
    flow: FlowType? = null,
    leading: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    statementMonth: Int? = null,
    unsent: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        UnsentBadge(unsent = unsent) {
            when {
                leading != null -> leading()
                flow != null -> Box(
                    modifier = Modifier.size(SiglaSize.Regular.size),
                    contentAlignment = Alignment.Center,
                ) {
                    FlowIcon(flow = flow, size = flowIconSize)
                }
                icon != null -> CategoryBadge(icon = icon)
                else -> Sigla(text = sigla)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(textGap),
        ) {
            Text(
                text = title,
                variant = TextVariant.BodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note != null) {
                Text(text = note, variant = TextVariant.Caption, color = noteColor, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            } else if (supporting != null) {
                supporting()
            }
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(textGap),
        ) {
            MoneyText(
                cents = amountCents,
                currencyCode = currencyCode,
                type = amountType,
                variant = TextVariant.AmountSmall,
                showSign = showSign,
            )
            if (status != null && note == null) StatusBadge(status = status, statementMonth = statementMonth)
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        LedgerRowContent(
            sigla = "in",
            title = "Mercado Zona Sul",
            amountCents = -18742,
            status = StatusType.OnInvoice,
        )
    }
}
