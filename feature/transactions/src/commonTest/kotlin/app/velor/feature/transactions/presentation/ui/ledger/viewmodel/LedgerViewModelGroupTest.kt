package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.LedgerScreenAnalytic
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.presentation.testAccount
import app.velor.feature.transactions.presentation.testCategory
import app.velor.feature.transactions.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LedgerViewModelGroupTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(listOf(testAccount("a")))
    private val categories = FakeCategoryRepository(
        listOf(testCategory("food"), testCategory("pay", CategoryFlow.INCOME)),
    )
    private val transactions = FakeFinancialTransactionRepository(
        listOf(
            testTransaction("paid"),
            testTransaction("june", date = LocalDate(2026, 6, 10), settled = false)
                .copy(onNextStatement = true, seriesId = "s", installmentNumber = 1),
            testTransaction("may", date = LocalDate(2026, 5, 20), settled = false)
                .copy(onNextStatement = true, seriesId = "s", installmentNumber = 1),
        ),
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(institutions: InstitutionRepository = FakeInstitutionRepository()) = LedgerViewModel(
        key = null,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(FakeLedgerReadingRepository(accounts, transactions), clock, dispatcher),
        categories = categories,
        series = FakeTransactionSeriesRepository(),
        institutions = institutions,
        settleEntry = SettleEntryUseCase(
            SetTransactionSettledUseCase(transactions, accounts, FakeTransactionSeriesRepository(), clock),
            UndoSaveTransactionUseCase(transactions, clock),
            clock,
        ),
        messenger = messenger,
        clock = clock,
        entryTitles = { GenericEntryTitles(transfer = "Transferencia", adjustment = "Ajuste") },
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, LedgerScreenAnalytic),
    )

    private fun LedgerViewModel.entryIds() = uiState.value.items
        .filterIsInstance<LedgerListItem.Entry>().map { it.entry.id }

    private fun LedgerViewModel.groupIds() = uiState.value.items
        .filterIsInstance<LedgerListItem.GroupEntry>().map { it.entry.id }

    @Test
    fun `GIVEN marked installments WHEN opening the month they count in THEN the group comes first with its total`() =
        runTest {
            val viewModel = viewModel()

            viewModel.nextMonth()

            val items = viewModel.uiState.value.items
            val header = items.first() as LedgerListItem.GroupHeader
            assertEquals(YearMonth(2026, 6), header.purchaseMonth)
            assertEquals(-1_000L, header.totalCents)
            assertEquals(listOf("june"), viewModel.groupIds())
            val entry = (items[1] as LedgerListItem.GroupEntry).entry
            assertEquals(LedgerEntryStatus.Pending, entry.status)
            assertTrue(entry.canPay)
            assertEquals(LocalDate(2026, 6, 10), entry.date)
            assertTrue(items.none { it is LedgerListItem.Empty })
        }

    @Test
    fun `GIVEN a month with only the group WHEN listing THEN there is no empty state and the keys are unique`() =
        runTest {
            val viewModel = viewModel()

            viewModel.nextMonth()

            val keys = viewModel.uiState.value.items.map { it.key }
            assertEquals(keys.size, keys.toSet().size)
            assertEquals(2, keys.size)
        }

    @Test
    fun `GIVEN no marked installment counting in the month WHEN opening it THEN nothing changes`() = runTest {
        val viewModel = viewModel()

        viewModel.nextMonth()
        viewModel.nextMonth()

        val items = viewModel.uiState.value.items
        assertTrue(items.none { it is LedgerListItem.GroupHeader || it is LedgerListItem.GroupEntry })
        assertTrue(items.single() is LedgerListItem.Empty)
    }

    @Test
    fun `GIVEN the current month with a group WHEN opening THEN the group precedes the days and today stays one`() =
        runTest {
            val viewModel = viewModel()

            val items = viewModel.uiState.value.items
            assertEquals(listOf("may"), viewModel.groupIds())
            assertTrue(items.first() is LedgerListItem.GroupHeader)
            assertEquals(1, items.count { it is LedgerListItem.DayHeader && it.today })
            val firstDay = items.indexOfFirst { it is LedgerListItem.DayHeader }
            assertTrue(firstDay > items.indexOfLast { it is LedgerListItem.GroupEntry })
        }

    @Test
    fun `GIVEN the group WHEN filtering THEN expenses keep it and income and to resolve drop it`() = runTest {
        val viewModel = viewModel()
        viewModel.nextMonth()

        viewModel.selectFilter(StatementFilter.EXPENSE)
        assertEquals(listOf("june"), viewModel.groupIds())

        viewModel.selectFilter(StatementFilter.INCOME)
        assertTrue(viewModel.groupIds().isEmpty())
        assertTrue(viewModel.uiState.value.items.single() is LedgerListItem.Empty)

        viewModel.selectFilter(StatementFilter.TO_RESOLVE)
        assertTrue(viewModel.groupIds().isEmpty())
        assertEquals(setOf("may"), viewModel.entryIds().toSet())
    }

    @Test
    fun `GIVEN a group row WHEN paying it THEN it is marked paid like any other row`() = runTest {
        val viewModel = viewModel()
        viewModel.nextMonth()

        viewModel.payEntry("june")

        assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
        val paid = viewModel.uiState.value.items[1] as LedgerListItem.GroupEntry
        assertEquals(LedgerEntryStatus.Settled, paid.entry.status)
    }
}
