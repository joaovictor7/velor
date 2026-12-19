package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Before
import org.junit.Test

class Bloco7VisualTest : VisualTestBase("bloco7") {

    @Before
    fun prepare() {
        showKeyboardWithoutHardware()
    }

    @After
    fun cleanUp() {
        unfreezeRotation()
        shell("settings put secure show_ime_with_hard_keyboard 0")
    }

    private fun openLedger() {
        launch()
        waitFor("Início")
        tap("Extrato")
        waitFor("saldo")
    }

    private fun scrollUp() {
        shell("input swipe 540 700 540 2100 250")
        android.os.SystemClock.sleep(700)
    }

    @Test
    fun a_month_and_filters() {
        seed { sampleBlock7() }
        openLedger()
        shot("01-today-position")
        scrollUp()
        shot("01b-month-header")
        tap("A resolver")
        shot("02-to-resolve")
        tap("Entradas")
        shot("03-income")
        tap("Saídas")
        shot("04-expense")
        tap("Tudo")
        shot("04b-all-top")
        tap("Buscar")
        focusField(0)
        type("mercado")
        shot("05-search-text")
        type("zzz", clear = true)
        shot("06-search-empty")
        type("1.234", clear = true)
        shot("07-search-amount")
        type("Alimentacao", clear = true)
        shot("08-search-category")
        hideKeyboard()
        tap("Buscar")
        tap("Mês anterior")
        shot("09-previous-month")
        tap("Próximo mês")
        tap("Extrato")
        waitFor("saldo")
        shot("10-back-to-today")
    }

    @Test
    fun b_details_and_actions() {
        seed { sampleBlock7() }
        openLedger()
        tap("Mercado Zona Sul")
        waitFor("Lançamento")
        shot("20-detail-simple")
        back()
        waitFor("saldo")
        shot("21-back-from-detail")
    }

    @Test
    fun c_special_details() {
        seed { sampleBlock7() }
        openLedger()
        tap("Notebook")
        waitFor("Repetição")
        shot("22-detail-installment")
        back()
        tap("Reserva")
        waitFor("De")
        shot("23-detail-transfer")
        back()
        tap("Ajuste de saldo")
        waitFor("Excluir")
        shot("24-detail-adjustment")
        back()
    }

    @Test
    fun d_pay_and_delete() {
        seed { sampleBlock7() }
        openLedger()
        tap("Marcar Conta de luz como pago")
        waitFor("Desfazer")
        shot("30-paid-toast")
        tap("Desfazer")
        tap("Conta de luz")
        waitFor("Excluir")
        tap("Excluir")
        waitFor("Desfazer")
        shot("31-deleted-toast")
        tap("Desfazer")
        waitFor("saldo")
        shot("32-restored")
        seed {
            val list = get<FinancialTransactionRepository>().observeAll().first()
            log("rows after undo: ${list.size}")
        }
    }

    @Test
    fun e_account_detail() {
        seed { sampleBlock7() }
        launch()
        waitFor("Início")
        tap("Contas")
        waitFor("Conta corrente")
        tap("Conta corrente")
        waitFor("Lançar")
        shot("40-account-top")
        tap("Lançar")
        waitFor("Quanto saiu")
        shot("41-launch-from-account")
    }

    @Test
    fun f_dark_scale_hidden() {
        seed { sampleBlock7() }
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        setHideValues(true)
        openLedger()
        shot("50-dark-1.3x-hidden")
    }

    @Test
    fun g_empty_and_big() {
        seed { sampleBlock7(); clearFinance() }
        openLedger()
        shot("60-empty")
        seed { sampleBlock7(extra = 5_000) }
        tap("Início")
        tap("Extrato")
        val start = System.currentTimeMillis()
        waitFor("saldo")
        log("big ledger ready in ${System.currentTimeMillis() - start} ms")
        shot("61-big-month")
        tap("A resolver")
        shot("62-big-resolve")
        tap("Buscar")
        focusField(0)
        type("Mercado 700")
        shot("63-big-search")
    }
}
