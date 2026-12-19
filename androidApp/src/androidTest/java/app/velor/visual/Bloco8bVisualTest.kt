package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import org.junit.After
import org.junit.Before
import org.junit.Test

class Bloco8bVisualTest : VisualTestBase("bloco8b") {

    @Before
    fun prepare() {
        showKeyboardWithoutHardware()
    }

    @After
    fun cleanUp() {
        unfreezeRotation()
        shell("settings put secure show_ime_with_hard_keyboard 0")
    }

    private var run = 0L

    private fun scrollDown() {
        shell("input swipe 360 1000 360 300 250")
        android.os.SystemClock.sleep(700)
    }

    private fun scrollUp() {
        shell("input swipe 360 300 360 1000 250")
        android.os.SystemClock.sleep(700)
    }

    private fun seedSeries() {
        launch()
        waitFor("Início")
        seed {
            sampleBlock7()
            val create = get<CreateSeriesUseCase>()
            val ids = get<IdGenerator>()
            val today = get<FinanceClock>().today()
            val expense = ids.categoryId(DefaultCategory.entries.first { it.flow == CategoryFlow.EXPENSE }.key)
            fun draft(id: String, kind: SeriesKind, cents: Long, count: Int?, months: Int, account: String, name: String) =
                SeriesDraft(
                    id = id, kind = kind, type = TransactionType.EXPENSE, amountMagnitudeCents = cents,
                    installments = count, date = today.minus(months, DateTimeUnit.MONTH), firstSettled = true,
                    accountId = account, categoryId = expense, description = name,
                )
            run = System.currentTimeMillis()
            val gym = "b8b-gym-$run"
            create(draft(gym, SeriesKind.MONTHLY, 8_900L, null, 2, "b7-b", "Academia"))
            create(draft("b8b-sofa-$run", SeriesKind.INSTALLMENT, 120_000L, 4, 1, "b7-b", "Sofa"))
            create(draft("b8b-chair-$run", SeriesKind.INSTALLMENT, 60_000L, 3, 0, "b7-a", "Cadeira"))
            val repository = get<FinancialTransactionRepository>()
            val previous = today.minus(1, DateTimeUnit.MONTH)
            val gymLast = repository.observeAll().first().first {
                it.seriesId == gym && it.occurrenceMonth == YearMonth(previous.year, previous.month)
            }
            repository.upsert(gymLast.copy(settledOn = gymLast.date))
        }
    }

    private fun logSeries(tag: String) = seed {
        val list = get<FinancialTransactionRepository>().observeAll().first()
        val series = get<TransactionSeriesRepository>().observeAll().first()
        log(
            "$tag: " + series.filter { it.id.endsWith("-$run") }.joinToString { "${it.id}[end=${it.endDate},day=${it.dayOfMonth},${it.description}]" } +
                " rows=" + list.filter { it.seriesId?.endsWith("-$run") == true }.sortedBy { it.date }
                    .joinToString { "${it.seriesId}/${it.installmentNumber ?: it.occurrenceMonth}=${it.description}/${it.amountCents}/${it.date}/${it.settledOn}" },
        )
    }

    private fun openDetail(label: String) {
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
        tap(label)
        waitFor("Repetição")
    }

    @Test
    fun a_monthly_edit_and_undo() {
        seedSeries()
        openDetail("Academia")
        shot("01-detail-monthly")
        tap("Editar")
        waitFor("Esta e as próximas")
        shot("02-edit-sheet")
        tap("Esta e as próximas")
        waitFor("Dia do mês")
        shot("03-edit-form")
        typeInto(0, "Academia Plus", clear = true)
        hideKeyboard()
        typeInto(1, "20", clear = true)
        hideKeyboard()
        shot("04-edit-filled")
        tap("Salvar")
        waitFor("Lançamentos salvos")
        shot("05-saved")
        logSeries("after edit")
        tap("Desfazer")
        android.os.SystemClock.sleep(1500)
        logSeries("after undo")
    }

    @Test
    fun b_edit_only_this() {
        seedSeries()
        openDetail("Academia")
        tap("Editar")
        waitFor("Só esta")
        tap("Só esta")
        waitFor("Dia do mês")
        shot("10-only-this-form")
    }

    @Test
    fun c_delete_and_undo() {
        seedSeries()
        openDetail("Academia")
        scrollDown()
        shot("19-detail-actions")
        tap("Excluir")
        waitFor("Esta e as próximas")
        shot("20-delete-sheet")
        tap("Esta e as próximas")
        waitFor("Lançamentos excluídos")
        shot("21-deleted")
        logSeries("after delete")
        tap("Desfazer")
        android.os.SystemClock.sleep(1500)
        logSeries("after undo")
    }

    @Test
    fun d_stop_repeating_and_undo() {
        seedSeries()
        openDetail("Academia")
        tap("Parar de repetir")
        waitFor("Parar de repetir a partir daqui")
        shot("30-stop-sheet")
        tap("Parar de repetir a partir daqui")
        waitFor("Repetição encerrada")
        shot("31-stopped")
        logSeries("after stop")
        tap("Desfazer")
        android.os.SystemClock.sleep(1500)
        logSeries("after undo")
    }

    @Test
    fun e_installment_edit() {
        seedSeries()
        openDetail("Sofa")
        shot("40-detail-installment")
        tap("Editar")
        waitFor("Esta e as próximas")
        shot("41-installment-sheet")
        tap("Esta e as próximas")
        waitFor("Dia do mês")
        shot("42-installment-form")
        typeInto(0, "Sofa novo", clear = true)
        hideKeyboard()
        tap("Salvar")
        waitFor("Lançamentos salvos")
        logSeries("after installment edit")
    }

    @Test
    fun f_paid_and_statement() {
        seedSeries()
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
        scrollUp()
        tap("Mês anterior")
        tap("Academia")
        waitFor("Repetição")
        shot("50-paid-detail")
        tap("Editar")
        waitFor("Esta e as próximas")
        shot("51-paid-sheet")
        back()
        back()
        waitFor("saldo")
        scrollUp()
        tap("Próximo mês")
        repeat(6) {
            if (!exists("Cadeira")) {
                shell("input swipe 360 900 360 650 250")
                android.os.SystemClock.sleep(700)
            }
        }
        tap("Cadeira")
        waitFor("Repetição")
        shot("52-statement-detail")
        scrollDown()
        tap("Excluir")
        waitFor("Esta e as próximas")
        shot("53-statement-delete-sheet")
    }

    @Test
    fun g_duplicate_series_entry() {
        seedSeries()
        openDetail("Academia")
        tap("Duplicar")
        waitFor("Quanto saiu")
        shot("60-duplicate-form")
        tap("Salvar")
        waitFor("Lançamento salvo")
        logSeries("after duplicate")
    }

    @Test
    fun h_dark_scaled() {
        seedSeries()
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        openDetail("Academia")
        shot("70-dark-1.3x-detail")
        tap("Editar")
        waitFor("Esta e as próximas")
        shot("71-dark-1.3x-sheet")
        tap("Esta e as próximas")
        waitFor("Dia do mês")
        shot("72-dark-1.3x-form")
    }

    @Test
    fun i_series_values_in_the_form() {
        seedSeries()
        seed {
            val repository = get<FinancialTransactionRepository>()
            val today = get<FinanceClock>().today()
            val month = YearMonth(today.year, today.month)
            val own = repository.observeAll().first()
                .first { it.seriesId == "b8b-gym-$run" && it.occurrenceMonth == month }
            repository.upsert(own.copy(description = "Academia especial", amountCents = -12_000L, settledOn = null))
        }
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
        tap("Academia especial")
        waitFor("Repetição")
        tap("Editar")
        waitFor("Esta e as próximas")
        tap("Esta e as próximas")
        waitFor("Dia do mês")
        shot("80-series-values-this-and-next")
        back()
        waitFor("Repetição")
        tap("Editar")
        waitFor("Só esta")
        tap("Só esta")
        waitFor("Dia do mês")
        shot("81-own-values-only-this")
    }

    @Test
    fun j_duplicate_hidden_values_installments() {
        seedSeries()
        setHideValues(true)
        openDetail("Academia")
        tap("Duplicar")
        waitFor("Quanto saiu")
        scrollDown()
        tap("Parcelar")
        scrollDown()
        shot("82-duplicate-installments-hidden")
        setHideValues(false)
    }

    @Test
    fun k_monthly_in_the_past_warns_overdue() {
        seedSeries()
        waitFor("Início")
        tap("Lançar")
        waitFor("Quanto saiu")
        tap("5")
        tap("0")
        tap("0")
        tap("Continuar")
        waitFor("Outra data")
        tap("Outra data")
        waitFor("OK")
        repeat(3) { tap("Mudar para o mês anterior") }
        tap("1 de setembro de 2026")
        tap("OK")
        scrollDown()
        tap("Todo mês")
        shot("83-monthly-overdue-warning")
    }

    @Test
    fun l_installment_edit_to_statement_account_warns() {
        seedSeries()
        openDetail("Sofa")
        tap("Editar")
        waitFor("Esta e as próximas")
        tap("Esta e as próximas")
        waitFor("Dia do mês")
        tap("Carteira")
        waitFor("Conta corrente")
        tap("Conta corrente")
        scrollDown()
        shot("84-installment-statement-warning")
    }

    private fun openPaidGym() {
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
        scrollUp()
        tap("Mês anterior")
        tap("Academia")
        waitFor("Repetição")
    }

    @Test
    fun m_paid_edit_only_this_and_undo() {
        seedSeries()
        openPaidGym()
        shot("90-paid-detail")
        tap("Editar")
        waitFor("Esta e as próximas")
        shot("91-paid-edit-sheet")
        tap("Só esta")
        waitFor("Dia do mês")
        shot("92-paid-form-readonly")
        typeInto(0, "Academia Total", clear = true)
        hideKeyboard()
        shot("93-paid-form-typed")
        tap("Salvar")
        waitFor("Desfazer")
        shot("94-paid-saved")
        logSeries("after paid edit")
        tap("Desfazer")
        android.os.SystemClock.sleep(1500)
        logSeries("after paid undo")
    }

    @Test
    fun n_paid_edit_this_and_next_notice() {
        seedSeries()
        openPaidGym()
        tap("Editar")
        waitFor("Esta e as próximas")
        tap("Esta e as próximas")
        waitFor("Dia do mês")
        shot("95-paid-this-and-next-form")
        typeInto(1, "20", clear = true)
        hideKeyboard()
        shot("96-paid-this-and-next-day-only")
        typeInto(0, "Academia Total", clear = true)
        hideKeyboard()
        shot("97-paid-this-and-next-mixed")
    }

    @Test
    fun o_paid_delete_whole_series_and_undo() {
        seedSeries()
        openPaidGym()
        scrollDown()
        tap("Excluir")
        waitFor("Excluir a série inteira")
        shot("100-delete-sheet-three-options")
        tap("Excluir a série inteira")
        waitFor("Excluir a série inteira?")
        shot("101-confirm")
        logSeries("before delete all")
        tap("Excluir tudo")
        waitFor("Desfazer")
        shot("102-series-deleted")
        logSeries("after delete all")
        tap("Desfazer")
        android.os.SystemClock.sleep(1500)
        shot("103-series-undone")
        logSeries("after delete all undo")
    }

    @Test
    fun p_delete_whole_series_dark_scaled_hidden() {
        seedSeries()
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        openPaidGym()
        scrollDown()
        tap("Excluir")
        waitFor("Excluir a série inteira")
        shot("104-dark-1.3x-sheet")
        tap("Excluir a série inteira")
        waitFor("Excluir a série inteira?")
        shot("105-dark-1.3x-confirm")
        tap("Cancelar")
        android.os.SystemClock.sleep(500)
        setHideValues(true)
        try {
            tap("Excluir")
            waitFor("Excluir a série inteira")
            tap("Excluir a série inteira")
            waitFor("Excluir a série inteira?")
            shot("106-dark-1.3x-confirm-hidden")
        } finally {
            setHideValues(false)
        }
    }
}
