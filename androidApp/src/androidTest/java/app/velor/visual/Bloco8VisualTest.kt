package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Before
import org.junit.Test

class Bloco8VisualTest : VisualTestBase("bloco8") {

    @Before
    fun prepare() {
        showKeyboardWithoutHardware()
    }

    @After
    fun cleanUp() {
        unfreezeRotation()
        shell("settings put secure show_ime_with_hard_keyboard 0")
    }

    private fun typeKeys(vararg keys: String) = keys.forEach { tap(it) }

    private fun scrollDown() {
        shell("input swipe 360 1000 360 300 250")
        android.os.SystemClock.sleep(700)
    }

    private fun scrollUp() {
        shell("input swipe 360 300 360 1000 250")
        android.os.SystemClock.sleep(700)
    }

    private fun openLaunch() {
        launch()
        waitFor("Início")
        tap("Lançar")
        waitFor("Quanto saiu")
        repeat(10) { if (exists("Lançamento salvo")) Thread.sleep(1_000) }
    }

    private fun fillExpense(account: String? = null) {
        typeKeys("1", "0", "0", "0", "0")
        tap("Continuar")
        tap("Categoria")
        waitFor("Nova categoria")
        tap("Alimentação")
        if (account != null) {
            tap("Conta")
            waitFor(account)
            tap(account)
        }
    }

    private fun logTransactions(tag: String) = seed {
        val list = get<FinancialTransactionRepository>().observeAll().first()
        val series = get<TransactionSeriesRepository>().observeAll().first()
        log(
            "$tag: series=${series.size} rows=" + list.sortedBy { it.date }.joinToString {
                "${it.installmentNumber ?: it.occurrenceMonth}=${it.amountCents}/${it.date}/settled=${it.settledOn}"
            },
        )
    }

    private fun openLedgerFromHome() {
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
    }

    @Test
    fun a_installments_total_and_each() {
        seed { sampleBlock7() }
        openLaunch()
        fillExpense(account = "Carteira")
        scrollDown()
        shot("01-repeat-chips")
        tap("Parcelar")
        scrollDown()
        shot("02-installments-default")
        typeInto(0, "3", clear = true)
        hideKeyboard()
        shot("03-total-preview")
        tap("Valor da parcela")
        shot("04-each-preview")
        tap("Valor total")
        tap("Salvar")
        waitFor("Parcelas salvas")
        shot("05-saved-toast")
        logTransactions("after save")
        tap("Desfazer")
        android.os.SystemClock.sleep(1500)
        logTransactions("after undo")
    }

    @Test
    fun b_count_errors() {
        seed { sampleBlock7() }
        openLaunch()
        fillExpense(account = "Carteira")
        scrollDown()
        tap("Parcelar")
        scrollDown()
        typeInto(0, "1", clear = true)
        hideKeyboard()
        shot("10-one-installment")
        typeInto(0, "100", clear = true)
        hideKeyboard()
        shot("11-hundred-installments")
        tap("Salvar")
        shot("12-save-blocked")
        logTransactions("after blocked save")
    }

    @Test
    fun c_monthly_and_ledger() {
        seed { sampleBlock7() }
        openLaunch()
        fillExpense(account = "Carteira")
        scrollDown()
        tap("Todo mês")
        scrollDown()
        shot("20-monthly")
        tap("Salvar")
        waitFor("Lançamento mensal salvo")
        shot("21-monthly-toast")
        logTransactions("after monthly")
        openLedgerFromHome()
        shot("22-ledger-monthly")
        scrollUp()
        tap("Próximo mês")
        shot("23-ledger-next-month")
    }

    @Test
    fun d_on_statement_and_next_month() {
        seed { sampleBlock7() }
        openLaunch()
        fillExpense(account = "Conta corrente")
        scrollDown()
        tap("Parcelar")
        scrollDown()
        typeInto(0, "3", clear = true)
        hideKeyboard()
        shot("30-on-statement-locked")
        tap("Salvar")
        waitFor("Parcelas salvas")
        shot("31-saved")
        logTransactions("after statement")
        openLedgerFromHome()
        shot("32-ledger-statement")
        scrollUp()
        tap("Próximo mês")
        shot("33-ledger-next-month")
    }

    @Test
    fun e_out_of_calc() {
        seed { sampleBlock7() }
        openLaunch()
        fillExpense(account = "Carteira")
        scrollDown()
        shot("40-more-closed")
        tap("Mais opções")
        scrollDown()
        shot("41-more-open")
        tap("Fora dos cálculos")
        tap("Salvar")
        waitFor("Lançamento salvo")
        logTransactions("after excluded")
        openLedgerFromHome()
        shot("42-ledger-out-of-calc")
        tap("Alimentação")
        waitFor("Editar")
        tap("Editar")
        waitFor("Quanto saiu")
        scrollDown()
        shot("43-edit-opens-more-options")
    }

    @Test
    fun f_first_paid_and_pending_item15() {
        launch()
        waitFor("Início")
        seed {
            sampleBlock7()
            val create = get<CreateSeriesUseCase>()
            val ids = get<app.velor.core.domain.finance.provider.IdGenerator>()
            val today = get<FinanceClock>().today()
            val expenseCategory = ids.categoryId(
                DefaultCategory.entries.first { it.flow == CategoryFlow.EXPENSE }.key,
            )
            val created = create(
                SeriesDraft(
                    id = ids.newId(), kind = SeriesKind.INSTALLMENT, type = TransactionType.EXPENSE,
                    amountMagnitudeCents = 30_000L, installments = 3, date = today, firstSettled = false,
                    accountId = "b7-a", categoryId = expenseCategory, description = "Sofa",
                ),
            )
            log("created sofa: ${created::class.simpleName} ${(created as? app.velor.core.domain.finance.model.FinanceResult.Failure)?.error}")
        }
        openLedgerFromHome()
        tap("Sofa")
        waitFor("Repetição")
        shot("50-detail-on-statement")
        tap("Tirar da fatura")
        waitFor("Parcela fora da fatura")
        shot("51-taken-off")
        tap("Desfazer")
        android.os.SystemClock.sleep(1500)
        tap("Sofa")
        waitFor("Repetição")
        shot("52-back-on-statement")
        back()
        waitFor("saldo")
        seed {
            val repository = get<FinancialTransactionRepository>()
            val first = repository.observeAll().first().first { it.description == "Sofa" && it.installmentNumber == 1 }
            repository.upsert(first.copy(settledOn = get<FinanceClock>().today()))
        }
        tap("Sofa")
        waitFor("Repetição")
        shot("53-detail-paid-by-hand")
        tap("Marcar como pendente")
        waitFor("Marcado como pendente")
        shot("54-really-pending")
    }

    @Test
    fun g_dark_scaled() {
        seed { sampleBlock7() }
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        openLaunch()
        fillExpense(account = "Conta corrente")
        scrollDown()
        tap("Parcelar")
        scrollDown()
        shot("60-dark-1.3x-installments")
        scrollDown()
        shot("61-dark-1.3x-bottom")
        tap("Mais opções")
        scrollDown()
        shot("62-dark-1.3x-more")
    }

    @Test
    fun h_complete_occurrences_on_open() {
        seed {
            sampleBlock7()
            val before = get<FinancialTransactionRepository>().observeAll().first().count { it.seriesId == "b7-mon" }
            get<CompleteMonthlyOccurrencesUseCase>().invoke()
            kotlinx.coroutines.delay(1_000)
            val after = get<FinancialTransactionRepository>().observeAll().first().count { it.seriesId == "b7-mon" }
            val monthly = get<TransactionSeriesRepository>().observeAll().first().filter { it.kind == SeriesKind.MONTHLY }
            log("monthly series=${monthly.size} ids=${monthly.map { it.id }} b7-mon rows before=$before after=$after")
        }
    }
}
