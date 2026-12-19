package app.velor.visual

import app.velor.core.domain.enums.Theme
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
}
