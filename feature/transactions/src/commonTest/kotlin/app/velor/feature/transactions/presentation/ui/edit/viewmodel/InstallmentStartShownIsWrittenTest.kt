package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.dateInMonth
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.SavedSeries
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.testAccount
import app.velor.feature.transactions.presentation.testCategory
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class InstallmentStartShownIsWrittenTest {

    private val closingDays = listOf<Int?>(null, 10, 20, 31)
    private val settleFromDates = listOf<LocalDate?>(
        null,
        LocalDate(2026, 5, 1),
        LocalDate(2026, 6, 1),
        LocalDate(2026, 7, 1),
    )
    private val accounts = closingDays.flatMap { closing ->
        settleFromDates.map { from ->
            testAccount("$closing-$from").copy(settleInstallmentsFrom = from, statementClosingDay = closing)
        }
    }
    private val create = CreateSeriesUseCase(
        FakeTransactionSeriesRepository(transactions = FakeFinancialTransactionRepository()),
        FakeFinancialAccountRepository(accounts),
        FakeCategoryRepository(listOf(testCategory("food"))),
        FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW),
        SequentialIdGenerator(),
    )

    @Test
    fun `GIVEN every date closing and choice WHEN the form is saved THEN what it shows is what is written`() =
        runTest {
            var cases = 0
            for (account in accounts) for (month in 4..8) for (day in listOf(5, 10, 19, 20, 25, 31)) {
                for (choice in listOf<Boolean?>(null, true, false)) for (settled in listOf(false, true)) {
                    val date = dateInMonth(LocalDate(2026, month, 1).yearMonth, day)
                    val state = TransactionEditUiState(
                        status = EntryStatus.Ready,
                        today = TEST_TODAY,
                        accounts = listOf(
                            AccountOption(
                                id = account.id,
                                name = account.name,
                                sigla = account.sigla,
                                archived = false,
                                settleInstallmentsFrom = account.settleInstallmentsFrom,
                                statementClosingDay = account.statementClosingDay,
                            ),
                        ),
                        form = EntryForm(
                            amount = AmountInput.of(30_000L),
                            date = date,
                            settled = settled,
                            accountId = account.id,
                            expenseCategoryId = "food",
                            repeat = EntryRepeat.Installments,
                            installmentCount = "3",
                        ),
                        statementChoice = choice,
                    )
                    val draft = state.form.toSeriesDraft("s${cases++}", TEST_TODAY, state.firstOnStatement)
                    val written = assertIs<FinanceResult.Success<SavedSeries>>(create(draft!!)).value.write.upserts
                    val first = written.first { it.installmentNumber == 1 }
                    val label = "${account.id} $date $choice $settled"
                    assertEquals(state.firstOnStatement, !first.onNextStatement, label)
                    assertEquals(
                        state.firstInstallmentCountsAsPaid,
                        Ledger(listOf(account), written, TEST_TODAY).status(first) == TransactionStatus.ON_STATEMENT,
                        label,
                    )
                    val paidOnCreation = written.count { it.onNextStatement && it.settledOn != null }
                    assertEquals(state.installmentsPaidOnCreation, paidOnCreation, label)
                    val firstPaid = if (state.firstOnStatement) {
                        state.form.settled && !state.firstInstallmentCountsAsPaid
                    } else {
                        state.installmentsPaidOnCreation > 0
                    }
                    assertEquals(firstPaid, first.settledOn != null, label)
                }
            }
            assertTrue(cases > 1_000)
        }
}
