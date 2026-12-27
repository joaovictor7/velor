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
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_arrow_forward
import app.velor.core.designsystem.resources.ledger_transfer_description
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val rowMinHeight = VelorTheme.sizing.controlLg
private val textGap = VelorTheme.spacing.xxs
private val payTouchSize = VelorTheme.sizing.controlSm
private val accountGap = VelorTheme.spacing.xs
private val flowIconSize = VelorTheme.sizing.iconXl
private const val META_SEPARATOR = " · "
private const val SIGLA_LETTERS = 2
private const val TRANSFER_SEPARATOR = " → "
private val transferArrowSize = VelorTheme.sizing.iconSm

/**
 * Row of the ledger table. Columns hidden by [level] move to the meta line. The pay action sits
 * beside the clickable area, not inside it; a [resolved] row shows a filled check there instead. The account shows its
 * small logo when [accountLogoUrl] is set, and a repeating entry shows its installments or a symbol under the title.
 * An [unsent] row has the unsent seal on its leading mark and says it is not in the account yet.
 * With [transferTo] the account column shows the two accounts as small marks (logo, or the sigla when there is none)
 * with an arrow, and the meta line, when that column is hidden, reads "account → destination". [divider] false drops
 * the line under the row.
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
    accountSigla: String = "",
    transferTo: String? = null,
    transferToSigla: String = "",
    transferToLogoUrl: String? = null,
    status: StatusType? = null,
    amountCents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    amountType: MoneyType = MoneyType.Neutral,
    showSign: Boolean = true,
    selected: Boolean = false,
    accountLogoUrl: String? = null,
    installmentCurrent: Int? = null,
    installmentTotal: Int? = null,
    monthly: Boolean = false,
    yearly: Boolean = false,
    flow: FlowType? = null,
    urgency: DueUrgency = DueUrgency.Later,
    resolved: Boolean = false,
    payDescription: String? = null,
    payStateDescription: String? = null,
    statementMonth: Int? = null,
    onPay: (() -> Unit)? = null,
    onMarkPending: (() -> Unit)? = null,
    unsent: Boolean = false,
    divider: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val columns = level.columns()
    val statusLabel = status?.label(statementMonth)
    val accountText = account?.let { origin -> transferTo?.let { "$origin$TRANSFER_SEPARATOR$it" } ?: origin }
    val detail = listOfNotNull(
        meta,
        category.takeUnless { level.showCategory },
        accountText.takeUnless { level.showAccount },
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
                    .selectedState(selected)
                    .unsentState(unsent)
                    .padding(horizontal = tableRowHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tableColumnGap),
            ) {
                UnsentBadge(unsent = unsent) {
                    when {
                        flow != null -> Box(
                            modifier = Modifier.size(tableSiglaColumn),
                            contentAlignment = Alignment.Center,
                        ) { FlowIcon(flow = flow, size = flowIconSize) }
                        icon != null -> CategoryBadge(icon = icon)
                        else -> Sigla(text = sigla)
                    }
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
                            Repetition(
                                current = installmentCurrent,
                                total = installmentTotal,
                                monthly = monthly,
                                yearly = yearly,
                            )
                        }
                    }
                }
                if (level.showCategory) ColumnText(modifier = Modifier.width(columns.category), text = category)
                if (level.showAccount) {
                    if (account != null && transferTo != null) {
                        TransferAccounts(
                            modifier = Modifier.width(columns.account),
                            from = account,
                            fromSigla = accountSigla,
                            fromLogoUrl = accountLogoUrl,
                            to = transferTo,
                            toSigla = transferToSigla,
                            toLogoUrl = transferToLogoUrl,
                        )
                    } else if (account != null && accountLogoUrl != null) {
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
                        if (status != null) StatusBadge(status = status, statementMonth = statementMonth)
                    }
                }
                MoneyText(
                    modifier = Modifier.width(columns.amount),
                    cents = amountCents,
                    currencyCode = currencyCode,
                    type = amountType,
                    variant = TextVariant.AmountSmall,
                    showSign = showSign,
                    textAlign = TextAlign.End,
                )
                Spacer(modifier = Modifier.width(tablePayColumn))
            }
            if (onPay != null || resolved) {
                PayButton(
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = tableRowHorizontalPadding),
                    touchSize = payTouchSize,
                    description = payDescription,
                    paidState = payStateDescription,
                    urgency = urgency,
                    resolved = resolved && onPay == null,
                    onClick = onPay ?: onMarkPending,
                )
            }
        }
        if (divider) Divider()
    }
}

@Composable
private fun TransferAccounts(
    modifier: Modifier,
    from: String,
    fromSigla: String,
    fromLogoUrl: String?,
    to: String,
    toSigla: String,
    toLogoUrl: String?,
) {
    val spoken = stringResource(Res.string.ledger_transfer_description, from, to)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(accountGap),
    ) {
        Sigla(text = fromSigla.ifBlank { from }.take(SIGLA_LETTERS), size = SiglaSize.Tiny, imageUrl = fromLogoUrl)
        Icon(
            modifier = Modifier.size(transferArrowSize),
            painter = painterResource(Res.drawable.ic_arrow_forward),
            contentDescription = null,
            tint = VelorTheme.colors.muted,
        )
        Sigla(text = toSigla.ifBlank { to }.take(SIGLA_LETTERS), size = SiglaSize.Tiny, imageUrl = toLogoUrl)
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
