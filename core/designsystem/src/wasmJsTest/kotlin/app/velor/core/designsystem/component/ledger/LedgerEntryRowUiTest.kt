package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.velor.core.designsystem.component.progress.InstallmentBadge
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.installment_marks_description
import app.velor.core.designsystem.resources.ledger_entry_mark_pending
import app.velor.core.designsystem.resources.month_short_1
import app.velor.core.designsystem.resources.status_invoice_of_month
import app.velor.core.designsystem.resources.status_receivable
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.testing.ui.PHONE_WIDTH
import app.velor.core.testing.ui.assertWhole
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val CATEGORY = "Manutenção e reforma da casa de praia"
private const val ACCOUNT = "Banco Cooperativo Internacional Empresas"
private const val LONG_SUPPORT = "$CATEGORY · $ACCOUNT"

@OptIn(ExperimentalTestApi::class)
class LedgerEntryRowUiTest {

    private val installment = LedgerEntry(
        id = "1", kind = LedgerEntryKind.Expense, sigla = "CA", description = "Geladeira",
        categoryName = CATEGORY, accountName = ACCOUNT, counterAccountName = null,
        amountCents = -10_000, signed = true, date = LocalDate(2026, 12, 26),
        status = LedgerEntryStatus.NextInvoicePaid, installmentNumber = 1, installmentCount = 3,
        monthly = false, outOfCalc = false, canPay = false, simple = false, showAccount = true,
        statementMonth = 1,
    )

    @Test
    fun keepsTheInstallmentWholeBesideTheStatementBadge() = phoneUiTest {
        setThemedContent {
            Column {
                PaddedRow(installment)
                InstallmentBadge(current = 1, total = 3)
            }
        }
        val month = getString(Res.string.month_short_1).lowercase()
        val badge = hasText(getString(Res.string.status_invoice_of_month, month))
        val marks = hasContentDescription(getString(Res.string.installment_marks_description, 1, 3))
        awaitNode(badge)
        awaitNode(marks)

        val drawn = onAllNodes(marks, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(2, drawn.size)
        val (inRow, alone) = drawn
        assertEquals(alone.size.width, inRow.size.width)
        assertEquals(inRow.size.width.toFloat(), inRow.boundsInWindow.width)
        assertSupportStaysOffTheBadge(badge, hasText(LONG_SUPPORT), marks)
    }

    @Test
    fun keepsTheCategoryAndTheInstallmentBesideTheStatementBadge() = phoneUiTest {
        setThemedContent {
            Column {
                PaddedRow(installment.copy(categoryName = "Casa", accountName = "Cartão"))
                InstallmentBadge(current = 1, total = 3)
            }
        }
        val support = hasText("Casa · Cartão")
        val marks = hasContentDescription(getString(Res.string.installment_marks_description, 1, 3))
        awaitNode(support)
        awaitNode(marks)

        val (inRow, alone) = onAllNodes(marks, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(alone.size.width, inRow.size.width)
        assertEquals(inRow.size.width.toFloat(), inRow.boundsInWindow.width)
        assertTrue(onNode(support, useUnmergedTree = true).fetchSemanticsNode().size.width > 0)
    }

    @Test
    fun keepsTheLongNamesOffTheReceivableBadgeWithLargeText() = phoneUiTest(fontScale = 1.5f) {
        setThemedContent {
            PaddedRow(
                installment.copy(
                    kind = LedgerEntryKind.Income,
                    amountCents = 10_000,
                    status = LedgerEntryStatus.Pending,
                    installmentNumber = null,
                    installmentCount = null,
                    canPay = true,
                    statementMonth = null,
                ),
            )
        }
        val badge = hasText(getString(Res.string.status_receivable))
        awaitNode(badge)
        awaitNode(hasText(LONG_SUPPORT))

        assertSupportStaysOffTheBadge(badge, hasText(LONG_SUPPORT))
    }

    @Test
    fun opensTheEntryUpToTheRightEdgeAndKeepsTheCheckAction() = phoneUiTest {
        var opened = 0
        var markedPending = 0
        setThemedContent {
            LedgerEntryRow(
                entry = installment.copy(status = LedgerEntryStatus.Settled),
                onMarkPending = { markedPending++ },
                onClick = { opened++ },
            )
        }
        val row = hasText(installment.description) and hasClickAction()
        val check = hasContentDescription(getString(Res.string.ledger_entry_mark_pending, installment.description))
        awaitNode(row)
        awaitNode(check)
        assertEquals(PHONE_WIDTH, onNode(row).fetchSemanticsNode().boundsInWindow.right)

        onNode(row).performTouchInput { click(Offset(right - 1f, centerY)) }
        assertEquals(1, opened)
        assertEquals(0, markedPending)

        onNode(check).performClick()
        assertEquals(1, opened)
        assertEquals(1, markedPending)
    }

    @Composable
    private fun PaddedRow(entry: LedgerEntry) {
        LedgerEntryRow(
            modifier = Modifier.padding(horizontal = VelorTheme.spacing.md),
            entry = entry,
            onPay = { },
            onClick = { },
        )
    }

    private fun SkikoComposeUiTest.assertSupportStaysOffTheBadge(
        badge: SemanticsMatcher,
        vararg support: SemanticsMatcher,
    ) {
        val status = onNode(badge, useUnmergedTree = true)
        status.assertWhole()
        val start = status.fetchSemanticsNode().boundsInWindow.left

        support.forEach { matcher ->
            val node = onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().first()
            assertTrue(node.size.width > 0, matcher.description)
            assertTrue(node.positionInWindow.x + node.size.width <= start, "${matcher.description} $start")
        }
    }
}
