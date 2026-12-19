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
import androidx.compose.foundation.layout.size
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
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.badge.label
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.flow.FlowIcon
import app.velor.core.designsystem.component.flow.enums.FlowType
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
private val accountGap = VelorTheme.spacing.xs
private val flowIconSize = VelorTheme.sizing.iconXl
private const val META_SEPARATOR = " · "

/**
 * Row of the ledger table. Columns hidden by [level] move to the meta line. The pay action sits
 * beside the clickable area, not inside it; a [resolved] row shows a filled check there instead. The account shows its
 * small logo when [accountLogoUrl] is set, and a repeating entry shows its installments or a symbol under the title.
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
    accountLogoUrl: String? = null,
    installmentCurrent: Int? = null,
    installmentTotal: Int? = null,
    monthly: Boolean = false,
    flow: FlowType? = null,
    urgency: DueUrgency = DueUrgency.Later,
    resolved: Boolean = false,
    payDescription: String? = null,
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
                when {
                    flow != null -> Box(
                        modifier = Modifier.size(tableSiglaColumn),
                        contentAlignment = Alignment.Center,
                    ) { FlowIcon(flow = flow, size = flowIconSize) }
                    icon != null -> CategoryBadge(icon = icon)
                    else -> Sigla(text = sigla)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(textGap)) {
                    Text(text = title, variant = TextVariant.BodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val repeats = installmentCurrent != null && installmentTotal != null || monthly
                    if (detail != null || repeats) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(accountGap),
                        ) {
                            if (detail != null) {
                                Text(
                                    modifier = Modifier.weight(1f, fill = false),
                                    text = detail,
                                    variant = TextVariant.Caption,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Repetition(current = installmentCurrent, total = installmentTotal, monthly = monthly)
                        }
                    }
                }
                if (level.showCategory) ColumnText(modifier = Modifier.width(columns.category), text = category)
                if (level.showAccount) {
                    if (account != null && accountLogoUrl != null) {
                        Row(
                            modifier = Modifier.width(columns.account),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(accountGap),
                        ) {
                            AccountLogo(name = account, logoUrl = accountLogoUrl)
                            ColumnText(modifier = Modifier.weight(1f), text = account)
                        }
                    } else {
                        ColumnText(modifier = Modifier.width(columns.account), text = account)
                    }
                }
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
            if (onPay != null || resolved) {
                PayButton(
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = tableRowHorizontalPadding),
                    touchSize = payTouchSize,
                    description = payDescription,
                    urgency = urgency,
                    resolved = resolved && onPay == null,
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
                        category = "Mercado",
                        account = "Inter",
                        accountLogoUrl = "https://example.com/inter.svg",
                        installmentCurrent = 4,
                        installmentTotal = 10,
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
