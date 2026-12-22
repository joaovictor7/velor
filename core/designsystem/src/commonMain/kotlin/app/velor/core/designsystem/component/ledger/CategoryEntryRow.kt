package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.StatusBadge
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayShortMonthLabel
import kotlinx.datetime.LocalDate
import kotlin.math.abs

private const val DAY_DIGITS = 2
private val rowMinHeight = VelorTheme.sizing.controlMd
private val dayMinWidth = VelorTheme.sizing.iconLg
private val accountMaxWidth = VelorTheme.sizing.tileMinWidth

/**
 * Row of a list where every entry has the same category: the day takes the place of the category icon, and an expense
 * has no sign, because the whole list is of expenses.
 */
@Composable
fun CategoryEntryRow(
    modifier: Modifier = Modifier,
    entry: LedgerEntry,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(VelorTheme.radius.small)
    val income = entry.kind == LedgerEntryKind.Income
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .pointerInteraction(shape = shape)
                .clickable(role = Role.Button, onClick = onClick)
                .unsentState(entry.unsent)
                .defaultMinSize(minHeight = rowMinHeight)
                .padding(horizontal = VelorTheme.spacing.xxs, vertical = VelorTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            UnsentBadge(unsent = entry.unsent) { DayNumber(date = entry.date) }
            EntryTitle(modifier = Modifier.weight(1f), entry = entry)
            Column(horizontalAlignment = Alignment.End) {
                MoneyText(
                    cents = if (income) entry.amountCents else abs(entry.amountCents),
                    currencyCode = entry.currencyCode,
                    type = if (income) MoneyType.Income else entry.amountType(),
                    variant = TextVariant.AmountSmall,
                    showSign = income,
                )
                entry.statusType()?.let { StatusBadge(status = it, statementMonth = entry.statementMonth) }
            }
        }
        Divider()
    }
}

@Composable
private fun DayNumber(date: LocalDate) {
    val spoken = dayShortMonthLabel(date)
    Text(
        modifier = Modifier.widthIn(min = dayMinWidth).clearAndSetSemantics { contentDescription = spoken },
        text = date.day.toString().padStart(DAY_DIGITS, '0'),
        variant = TextVariant.MonoCaption,
        color = VelorTheme.colors.muted,
        maxLines = 1,
    )
}

@Composable
private fun EntryTitle(modifier: Modifier, entry: LedgerEntry) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = entry.displayTitle(),
            variant = TextVariant.BodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (entry.showAccount && entry.accountName.isNotBlank()) {
            AccountMark(
                modifier = Modifier.widthIn(max = accountMaxWidth),
                mark = LedgerAccountMark(entry.accountName, entry.accountLogoUrl, entry.accountLogoShared),
            )
        }
        Repetition(
            current = entry.installmentNumber,
            total = entry.installmentCount,
            monthly = entry.monthly,
            yearly = entry.yearly,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    val entry = LedgerEntry(
        id = "1",
        kind = LedgerEntryKind.Expense,
        sigla = "mo",
        description = "Aluguel",
        categoryName = "Moradia",
        accountName = "Inter",
        counterAccountName = null,
        amountCents = -165000,
        signed = true,
        date = LocalDate(2026, 12, 5),
        status = LedgerEntryStatus.Settled,
        installmentNumber = null,
        installmentCount = null,
        monthly = true,
        outOfCalc = false,
        canPay = false,
        simple = true,
        showAccount = true,
    )
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            CategoryEntryRow(entry = entry, onClick = { })
            CategoryEntryRow(
                entry = entry.copy(
                    description = "IPTU parcelado do apartamento",
                    installmentNumber = 4,
                    installmentCount = 5,
                    monthly = false,
                    unsent = true,
                ),
                onClick = { },
            )
            CategoryEntryRow(entry = entry.copy(status = LedgerEntryStatus.Pending), onClick = { })
        }
    }
}
