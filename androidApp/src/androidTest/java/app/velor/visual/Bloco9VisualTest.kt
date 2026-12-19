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
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import org.junit.After
import org.junit.Before
import org.junit.Test

class Bloco9VisualTest : VisualTestBase("bloco9") {

    @Before
    fun prepare() {
        showKeyboardWithoutHardware()
    }

    @After
    fun cleanUp() {
        unfreezeRotation()
        shell("settings put secure show_ime_with_hard_keyboard 0")
    }

    private fun openLaunch() {
        seed { sampleBlock9() }
        launch()
        waitFor("Início")
        tap("Lançar")
        waitFor("Quanto saiu")
    }

    private fun writeLine(text: String) {
        typeInto(0, text, clear = true)
    }

    private fun apply() {
        if (!exists("Aplicar")) hideKeyboard()
        tap("Aplicar")
        android.os.SystemClock.sleep(800)
    }

    @Test
    fun a_understood_complete() {
        openLaunch()
        shot("01-empty")
        writeLine("mercado 160 inter ontem")
        shot("02-card")
        checkKeyboard("card")
        apply()
        shot("03-applied")
    }

    @Test
    fun b_doubt() {
        openLaunch()
        writeLine("mercado 160 50 inter")
        shot("10-doubt")
        checkKeyboard("doubt")
    }

    @Test
    fun c_installments() {
        openLaunch()
        writeLine("mercado 3x 900 inter")
        shot("20-card")
        apply()
        shot("21-applied")
    }

    @Test
    fun d_transfer() {
        openLaunch()
        writeLine("transferi 500 do inter para poupanca")
        shot("30-card")
        apply()
        shot("31-applied")
    }

    @Test
    fun e_history() {
        openLaunch()
        writeLine("padaria 12")
        shot("40-card")
        apply()
        shot("41-applied")
    }

    @Test
    fun f_nothing_understood() {
        openLaunch()
        writeLine("160")
        shot("50-only-number")
        writeLine("bom dia")
        shot("51-no-number")
    }

    @Test
    fun g_changed_by_hand() {
        openLaunch()
        writeLine("x")
        hideKeyboard()
        tap("Conta")
        waitFor("Inter")
        tap("Inter")
        android.os.SystemClock.sleep(600)
        shot("60-hand-account")
        writeLine("mercado 160 nubank")
        shot("61-card-without-account")
        apply()
        shot("62-applied-keeps-inter")
    }

    @Test
    fun h_saved_in_statement() {
        openLaunch()
        writeLine("mercado 160 inter")
        apply()
        tap("Salvar")
        waitFor("Lançamento salvo")
        shot("70-saved")
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
        shot("71-statement")
    }

    @Test
    fun i_dark_font_large() {
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        openLaunch()
        writeLine("mercado 3x 900 inter ontem 5")
        shot("80-card-dark-large")
        checkKeyboard("dark-large")
        apply()
        shot("81-applied-dark-large")
    }

    @Test
    fun j_hidden_values() {
        setHideValues(true)
        openLaunch()
        writeLine("mercado 3x de 300 inter")
        shot("90-card-hidden")
        apply()
        shot("91-applied-hidden")
    }

    @Test
    fun k_second_text_applied() {
        openLaunch()
        writeLine("celular 3x de 300 inter ontem")
        apply()
        shot("100-first-applied")
        writeLine("mercado 160")
        shot("101-second-card")
        apply()
        shot("102-second-applied-back-to-defaults")
    }

    @Test
    fun l_new_warnings() {
        openLaunch()
        writeLine("fui 2 vezes no mercado 50")
        shot("110-quantity-warning")
        writeLine("mercado 50 mes passado")
        shot("111-date-warning")
        writeLine("x")
        hideKeyboard()
        tap("Entrada")
        android.os.SystemClock.sleep(500)
        writeLine("celular 3x de 300")
        shot("112-installment-value-not-applied")
    }

    @Test
    fun m_thousand_and_unreadable() {
        openLaunch()
        writeLine("aluguel 2 mil")
        shot("120-two-thousand")
        apply()
        shot("121-applied")
        writeLine("aluguel 2 mil e 500 inter")
        shot("122-unsupported-amount")
    }

    @Test
    fun n_series_differs_note() {
        launch()
        waitFor("Início")
        seed {
            sampleBlock7()
            val create = get<CreateSeriesUseCase>()
            val ids = get<IdGenerator>()
            val today = get<FinanceClock>().today()
            val expense = ids.categoryId(DefaultCategory.entries.first { it.flow == CategoryFlow.EXPENSE }.key)
            val gym = "b9-gym-${System.currentTimeMillis()}"
            create(
                SeriesDraft(
                    id = gym, kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE, amountMagnitudeCents = 8_900L,
                    date = today.minus(2, DateTimeUnit.MONTH), firstSettled = true, accountId = "b7-b",
                    categoryId = expense, description = "Academia",
                ),
            )
            val repository = get<FinancialTransactionRepository>()
            repository.observeAll().first().filter { it.seriesId == gym }
                .forEach { repository.upsert(it.copy(amountCents = -12_000L)) }
        }
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
        tap("Academia")
        waitFor("Repetição")
        tap("Editar")
        waitFor("Esta e as próximas")
        tap("Esta e as próximas")
        waitFor("Dia do mês")
        shot("130-series-differs-note")
    }
}
