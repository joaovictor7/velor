package app.velor.feature.transactions.presentation.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.feature.transactions.presentation.ui.ledger.LedgerScreen
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerStatus
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiState
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.testLedgerContent
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test

private const val ENTRIES = 12

@OptIn(ExperimentalTestApi::class)
class LedgerFutureHeaderUiTest {
    private fun entry(id: String) = LedgerListItem.Entry(
        LedgerEntry(
            id = id, kind = LedgerEntryKind.Expense, sigla = "ME", description = "Entry $id",
            categoryName = "Casa", accountName = "Carteira", counterAccountName = null,
            amountCents = -1_000, signed = true, date = LocalDate(2026, 3, 5),
            status = LedgerEntryStatus.Settled, installmentNumber = null, installmentCount = null,
            monthly = false, outOfCalc = false, canPay = false, simple = true, showAccount = true,
        ),
    )

    private val past = listOf(LedgerListItem.DayHeader(LocalDate(2026, 3, 5), today = false, totalCents = -12_345)) +
        (1..ENTRIES).map { entry("past$it") }
    private val future = (1..ENTRIES).map { entry("next$it") }

    @Test
    fun theOpenFutureSectionPinsItsHeaderWithNoOlderDayOverIt() = phoneUiTest {
        val items = past + LedgerListItem.FutureHeader(count = ENTRIES, totalCents = -98_765, expanded = true) + future
        setThemedContent {
            LedgerScreen(
                LedgerUiState(
                    status = LedgerStatus.Ready,
                    month = YearMonth(2026, 3),
                    content = testLedgerContent(items = items),
                ),
            )
        }
        waitForIdle()
        val list = onNode(hasScrollToIndexAction())

        // The summary takes the first index of the list.
        list.performScrollToIndex(1 + past.size + ENTRIES / 2)
        waitForIdle()

        val header = onNodeWithText("987,65", substring = true)
        header.assertIsDisplayed()
        check(header.getBoundsInRoot().top - list.getBoundsInRoot().top < (header.getBoundsInRoot().bottom - header.getBoundsInRoot().top)) {
            "header ${header.getBoundsInRoot()} list ${list.getBoundsInRoot()}"
        }
        onNodeWithText("123,45", substring = true).assertDoesNotExist()
    }
}
