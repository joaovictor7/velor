package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.StatusBadge
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.badge.label
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.CategoryIcon

private val rowMinHeight = VelorTheme.sizing.controlLg
private val textGap = VelorTheme.spacing.xxs
private val payTouchSize = VelorTheme.sizing.controlSm
private val payCircleSize = VelorTheme.sizing.controlXs
private const val META_SEPARATOR = " · "

/**
 * Row of the ledger table. Columns hidden by [level] move to the meta line. The pay action sits
 * beside the clickable area, not inside it.
 */
@Composable
fun LedgerTableRow(
    modifier: Modifier = Modifier,
    level: LedgerTableLevel,
    sigla: String,
    icon: CategoryIcon? = null,
    title: String,
    meta: String? = null,
    category: String? = null,
    account: String? = null,
    status: StatusType? = null,
    amountCents: Long,
    amountType: MoneyType = MoneyType.Neutral,
    selected: Boolean = false,
    onPay: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val columns = level.columns()
    val statusLabel = status?.label()
    val detail = listOfNotNull(
        meta,
        category.takeUnless { level.showCategory },
        account.takeUnless { level.showAccount },
        statusLabel.takeUnless { level.showStatus },
    ).joinToString(META_SEPARATOR).ifEmpty { null }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = rowMinHeight)
                .background(if (selected) colors.surface2 else Color.Transparent),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = rowMinHeight)
                    .pointerInteraction(shape = RectangleShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = tableRowHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tableColumnGap),
            ) {
                if (icon != null) CategoryBadge(icon = icon) else Sigla(text = sigla)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(textGap)) {
                    Text(text = title, variant = TextVariant.BodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (detail != null) {
                        Text(
                            text = detail,
                            variant = TextVariant.Caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (level.showCategory) ColumnText(modifier = Modifier.width(columns.category), text = category)
                if (level.showAccount) ColumnText(modifier = Modifier.width(columns.account), text = account)
                if (level.showStatus) {
                    Box(modifier = Modifier.width(columns.status)) {
                        if (status != null) StatusBadge(status = status)
                    }
                }
                MoneyText(
                    modifier = Modifier.width(columns.amount),
                    cents = amountCents,
                    type = amountType,
                    variant = TextVariant.AmountSmall,
                    showSign = true,
                    textAlign = TextAlign.End,
                )
                Spacer(modifier = Modifier.width(tablePayColumn))
            }
            if (onPay != null) {
                PayButton(
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = tableRowHorizontalPadding),
                    touchSize = payTouchSize,
                    circleSize = payCircleSize,
                    onClick = onPay,
                )
            }
        }
        Divider()
    }
}

@Composable
private fun ColumnText(modifier: Modifier, text: String?) {
    Text(
        modifier = modifier,
        text = text.orEmpty(),
        variant = TextVariant.BodySmall,
        color = VelorTheme.colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
            LedgerTableLevel.entries.forEach { level ->
                Column {
                    LedgerTableRow(
                        level = level,
                        sigla = "in",
                        title = "Mercado Zona Sul",
                        meta = "parcela 4/10",
                        category = "Mercado",
                        account = "Inter",
                        status = StatusType.Pending,
                        amountCents = -18742,
                        onPay = { },
                        onClick = { },
                    )
                    LedgerTableRow(
                        level = level,
                        sigla = "sa",
                        title = "Salário",
                        category = "Renda",
                        account = "Nubank",
                        status = StatusType.Receivable,
                        amountCents = 450000,
                        amountType = MoneyType.Income,
                        selected = true,
                        onClick = { },
                    )
                }
            }
        }
    }
}
