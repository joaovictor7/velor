package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayShortMonthLabel
import kotlinx.datetime.LocalDate

/**
 * The row of a [LedgerEntry] in the ledger table, the counterpart of [LedgerEntryRow]; [onPay] is shown only while the
 * entry can still be paid, and the check of a paid one is the button of [onMarkPending]. [showDate] adds the date of
 * the entry under the title, for groups whose header is not a day. [divider] false drops the line under the row, for
 * the last one of a day.
 */
@Composable
fun LedgerEntryTableRow(
    modifier: Modifier = Modifier,
    level: LedgerTableLevel,
    entry: LedgerEntry,
    selected: Boolean = false,
    onPay: (() -> Unit)? = null,
    onMarkPending: (() -> Unit)? = null,
    showDate: Boolean = false,
    divider: Boolean = true,
    onClick: () -> Unit,
) {
    val title = entry.displayTitle()
    val markable = onMarkPending != null && entry.showsPaidMark
    val transfer = entry.kind == LedgerEntryKind.Transfer
    val counter = entry.counterAccountName?.takeIf { transfer }
    LedgerTableRow(
        modifier = modifier,
        level = level,
        sigla = entry.sigla,
        icon = entry.icon,
        title = title,
        meta = if (showDate) dayShortMonthLabel(entry.date) else null,
        category = entry.categoryName?.takeIf {
            entry.kind == LedgerEntryKind.Income || entry.kind == LedgerEntryKind.Expense
        },
        account = entry.accountName,
        accountSigla = entry.accountSigla,
        transferTo = counter,
        transferToSigla = entry.counterAccountSigla,
        transferToLogoUrl = entry.counterAccountLogoUrl.takeUnless { entry.counterAccountLogoShared },
        status = entry.statusType(),
        statementMonth = entry.statementMonth,
        amountCents = entry.amountCents,
        currencyCode = entry.currencyCode,
        amountType = entry.amountType(),
        showSign = entry.signed,
        selected = selected,
        accountLogoUrl = entry.accountLogoUrl.takeUnless { counter != null && entry.accountLogoShared },
        installmentCurrent = entry.installmentNumber,
        installmentTotal = entry.installmentCount,
        monthly = entry.monthly,
        yearly = entry.yearly,
        flow = FlowType.Transfer.takeIf { transfer },
        urgency = entry.dueUrgency(),
        resolved = entry.showsPaidMark,
        payDescription = entry.payDescription(title, markable),
        payStateDescription = entry.paidStateDescription().takeIf { markable },
        onPay = if (entry.canPay) onPay else null,
        onMarkPending = onMarkPending.takeIf { markable },
        unsent = entry.unsent,
        divider = divider,
        onClick = onClick,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    val date = LocalDate(2026, 12, 18)
    val base = LedgerEntry(
        id = "1",
        kind = LedgerEntryKind.Expense,
        sigla = "me",
        description = "Mercado Zona Sul",
        categoryName = "Mercado",
        accountName = "Inter",
        counterAccountName = null,
        amountCents = -18742,
        signed = true,
        date = date,
        status = LedgerEntryStatus.Pending,
        installmentNumber = 4,
        installmentCount = 10,
        monthly = false,
        outOfCalc = false,
        canPay = true,
        simple = true,
        showAccount = true,
    )
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
            LedgerTableLevel.entries.forEach { level ->
                Column {
                    LedgerEntryTableRow(level = level, entry = base, onPay = { }, onClick = { })
                    LedgerEntryTableRow(level = level, entry = base, showDate = true, onPay = { }, onClick = { })
                    LedgerEntryTableRow(
                        level = level,
                        entry = base.copy(status = LedgerEntryStatus.AwaitingStatement),
                        onPay = { },
                        onClick = { },
                    )
                    LedgerEntryTableRow(
                        level = level,
                        entry = base.copy(
                            id = "2",
                            kind = LedgerEntryKind.Transfer,
                            description = "",
                            categoryName = null,
                            counterAccountName = "Nubank",
                            signed = false,
                            accountSigla = "IN",
                            accountLogoUrl = "https://example.com/inter.svg",
                            accountLogoShared = true,
                            counterAccountSigla = "NU",
                            counterAccountLogoUrl = "https://example.com/inter.svg",
                            counterAccountLogoShared = true,
                            status = LedgerEntryStatus.Settled,
                            installmentNumber = null,
                            installmentCount = null,
                            canPay = false,
                        ),
                        onClick = { },
                    )
                }
            }
        }
    }
}
