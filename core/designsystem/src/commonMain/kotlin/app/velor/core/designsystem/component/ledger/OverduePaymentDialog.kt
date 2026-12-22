package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.day_today
import app.velor.core.designsystem.resources.overdue_payment_on_date
import app.velor.core.designsystem.resources.overdue_payment_text
import app.velor.core.designsystem.resources.overdue_payment_title_paid
import app.velor.core.designsystem.resources.overdue_payment_title_received
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.monthAndYearInText
import app.velor.core.ui.resources.cancel
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes

/**
 * Asks when an overdue [entry] was paid, because only the person knows: on its own date ([onDatePaid]), and it was just
 * not marked, or [today] ([onToday]), and the entry moves to today. [onDismiss] leaves it unpaid.
 */
@Composable
fun OverduePaymentDialog(
    entry: LedgerEntry,
    today: LocalDate,
    onDatePaid: () -> Unit,
    onToday: () -> Unit,
    onDismiss: () -> Unit,
) {
    val date = "${entry.date.day} ${monthAndYearInText(entry.date, today.year)}"
    val title = if (entry.kind == LedgerEntryKind.Income) {
        Res.string.overdue_payment_title_received
    } else {
        Res.string.overdue_payment_title_paid
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(title), variant = TextVariant.Title) },
        text = {
            Text(
                text = stringResource(Res.string.overdue_payment_text, entry.displayTitle(), date),
                variant = TextVariant.BodySmall,
            )
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            ) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(Res.string.overdue_payment_on_date, date),
                    variant = ButtonVariant.Secondary,
                    onClick = onDatePaid,
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(Res.string.day_today),
                    variant = ButtonVariant.Secondary,
                    onClick = onToday,
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(UiRes.string.cancel),
                    variant = ButtonVariant.GhostMuted,
                    onClick = onDismiss,
                )
            }
        },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        OverduePaymentDialog(
            entry = LedgerEntry(
                id = "1",
                kind = LedgerEntryKind.Expense,
                sigla = "mo",
                description = "Energia",
                categoryName = "Moradia",
                accountName = "Inter",
                counterAccountName = null,
                amountCents = -14235,
                signed = true,
                date = LocalDate(2026, 12, 10),
                status = LedgerEntryStatus.Overdue,
                installmentNumber = null,
                installmentCount = null,
                monthly = false,
                outOfCalc = false,
                canPay = true,
                simple = true,
                showAccount = true,
            ),
            today = LocalDate(2026, 12, 18),
            onDatePaid = { },
            onToday = { },
            onDismiss = { },
        )
    }
}
