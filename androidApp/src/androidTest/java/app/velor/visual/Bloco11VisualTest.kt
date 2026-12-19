package app.velor.visual

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.junit.Test
import kotlin.time.Instant

class Bloco11VisualTest : VisualTestBase("bloco11") {

    private fun scrollDown() {
        shell("input swipe 360 1000 360 300 250")
        android.os.SystemClock.sleep(700)
    }

    private fun seedPaidSeries(accountId: String, name: String, outside: Boolean = false, archived: Boolean = false) {
        launch()
        waitFor("Início")
        seed {
            sampleBlock7()
            val accounts = get<FinancialAccountRepository>()
            val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
            fun account(archivedAt: Instant?) = FinancialAccount(
                id = accountId, name = "Reserva", sigla = "RE", kind = AccountKind.SAVINGS,
                openingBalanceCents = 100_000L, openingDate = LocalDate(2026, 1, 1),
                includeInTotal = !outside, archivedAt = archivedAt, createdAt = now, updatedAt = now,
            )
            if (outside || archived) {
                accounts.restore(accountId, now)
                accounts.upsert(account(null))
            }
            val ids = get<IdGenerator>()
            val today = get<FinanceClock>().today()
            val expense = ids.categoryId(DefaultCategory.entries.first { it.flow == CategoryFlow.EXPENSE }.key)
            get<CreateSeriesUseCase>()(
                SeriesDraft(
                    id = "b11-${System.currentTimeMillis()}", kind = SeriesKind.INSTALLMENT,
                    type = TransactionType.EXPENSE, amountMagnitudeCents = 60_000L, installments = 3,
                    date = today.minus(2, DateTimeUnit.MONTH), firstSettled = true, accountId = accountId,
                    categoryId = expense, description = name,
                ),
            )
            val repository = get<FinancialTransactionRepository>()
            repository.observeAll().first().filter { it.description == name && it.settledOn == null }
                .forEach { repository.upsert(it.copy(settledOn = it.date)) }
            if (archived) accounts.upsert(account(now))
        }
    }

    private fun openConfirm(name: String) {
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
        tap(name)
        waitFor("Repetição")
        scrollDown()
        tap("Excluir")
        waitFor("Excluir a série inteira")
        tap("Excluir a série inteira")
        waitFor("Excluir a série inteira?")
    }

    @Test
    fun a_account_outside_the_total() {
        seedPaidSeries("b11-out", "Cama fora do total", outside = true)
        openConfirm("Cama fora do total")
        shot("01-outside-total")
    }

    @Test
    fun b_archived_account() {
        seedPaidSeries("b11-arch", "Mesa arquivada", archived = true)
        openConfirm("Mesa arquivada")
        shot("02-archived")
    }

    @Test
    fun c_outside_the_total_hidden() {
        seedPaidSeries("b11-out", "Cama fora do total", outside = true)
        setHideValues(true)
        try {
            openConfirm("Cama fora do total")
            shot("03-outside-total-hidden")
        } finally {
            setHideValues(false)
        }
    }

    @Test
    fun d_archived_account_hidden() {
        seedPaidSeries("b11-arch", "Mesa arquivada", archived = true)
        setHideValues(true)
        try {
            openConfirm("Mesa arquivada")
            shot("04-archived-hidden")
        } finally {
            setHideValues(false)
        }
    }

    @Test
    fun e_account_that_counts_stays_as_before() {
        seedPaidSeries("b7-b", "Estante normal")
        openConfirm("Estante normal")
        shot("05-counting-account")
    }
}
