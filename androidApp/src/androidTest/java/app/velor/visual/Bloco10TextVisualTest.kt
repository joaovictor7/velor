package app.velor.visual

import org.junit.After
import org.junit.Before
import org.junit.Test

class Bloco10TextVisualTest : VisualTestBase("bloco10-texto") {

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
    fun a_type_on_the_card() {
        openLaunch()
        writeLine("mercado 160 inter ontem")
        shot("01-expense-type")
        writeLine("joao me pagou 80")
        shot("02-income-type")
    }

    @Test
    fun b_withdraw_one_account() {
        openLaunch()
        writeLine("saquei 200 do inter")
        shot("10-card")
        apply()
        shot("11-applied")
        tap("Salvar")
        android.os.SystemClock.sleep(600)
        shot("12-save-explains")
    }

    @Test
    fun c_negation() {
        openLaunch()
        writeLine("nao comprei o tenis de 300")
        shot("20-no-card")
    }

    @Test
    fun d_two_thousand_and_five_hundred() {
        openLaunch()
        writeLine("aluguel 2 mil e 500")
        shot("30-card")
        writeLine("viagem 1 milhao")
        shot("31-warning-only")
    }

    @Test
    fun e_font_1_3_full_card() {
        setFontScale(1.3f)
        openLaunch()
        writeLine("saquei 1.250 do inter dia 10 pix")
        shot("40-font-1-3-card")
        writeLine("celular 10 x 189,90 ontem inter")
        shot("41-font-1-3-card-warning")
    }
}
