package app.velor.core.designsystem.component.ledger

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.installment_marks_description
import app.velor.core.designsystem.resources.month_short_1
import app.velor.core.designsystem.resources.status_invoice_of_month
import app.velor.core.testing.ui.assertWhole
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LedgerEntryRowUiTest {

    private val installment = LedgerEntry(
        id = "1", kind = LedgerEntryKind.Expense, sigla = "CA", description = "Geladeira",
        categoryName = "Casa", accountName = "Cartão", counterAccountName = null,
        amountCents = -10_000, signed = true, date = LocalDate(2026, 12, 26),
        status = LedgerEntryStatus.NextInvoicePaid, installmentNumber = 1, installmentCount = 3,
        monthly = false, outOfCalc = false, canPay = false, simple = false, showAccount = true,
        statementMonth = 1,
    )

    @Test
    fun keepsTheInstallmentWholeBesideTheStatementBadge() = phoneUiTest {
        setThemedContent { LedgerEntryRow(entry = installment, onClick = { }) }
        val month = getString(Res.string.month_short_1).lowercase()
        val badge = hasText(getString(Res.string.status_invoice_of_month, month))
        val marks = hasContentDescription(getString(Res.string.installment_marks_description, 1, 3))
        awaitNode(badge)
        awaitNode(marks)

        val drawn = onAllNodes(marks, useUnmergedTree = true).fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.size.width > 0 }
        assertTrue(drawn.isNotEmpty())
        val countEnd = drawn.maxOf { it.positionInWindow.x + it.size.width }
        val statement = onNode(badge, useUnmergedTree = true)
        statement.assertWhole()
        val statementStart = statement.fetchSemanticsNode().boundsInWindow.left

        assertTrue(countEnd <= statementStart, "$countEnd $statementStart ${drawn.map { it.boundsInWindow }}")
    }
}
