package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Visual and behavior pass over the accounts block (list, form, detail, adjustment, archive, delete with undo), plus
 * back navigation, state across rotation and the keyboard. Records screenshots, accessibility dumps and `log.txt`
 * findings; the review reads the output. Run: see "Verificação visual pós-login" in the test handoff.
 */
class Bloco4VisualTest : VisualTestBase("bloco4") {

    private val back = "Voltar para a tela anterior"

    @Before
    fun prepare() {
        showKeyboardWithoutHardware()
        VisualHarness.institutions.value = InstitutionCatalog.Available(
            listOf(
                Institution("60701190", 341, "Itaú", "Itaú Unibanco S.A.", null),
                Institution("60746948", 237, "Bradesco", "Banco Bradesco S.A.", null),
            ),
        )
    }

    @After
    fun cleanUp() {
        unfreezeRotation()
        shell("settings put secure show_ime_with_hard_keyboard 0")
        VisualHarness.institutions.value = InstitutionCatalog.Unavailable
    }

    private fun openAccounts(expect: String) {
        launch()
        waitFor("Início")
        tap("Contas")
        waitFor(expect)
    }

    private fun openNewForm() {
        tap("Nova conta")
        waitFor("Salvar")
    }

    private fun openDetail(name: String) {
        tap(name)
        waitFor("Saldo hoje")
    }

    private fun typeKeys(vararg keys: String) = keys.forEach { tap(it) }

    @Test
    fun a_empty_and_create() {
        seed { clearFinance() }
        openAccounts("Nenhuma conta ainda")
        shot("01-list-empty")
        openNewForm()
        shot("02-form-new")
        tap("Salvar")
        shot("03-form-name-error")
        typeInto(0, "Nubank Teste")
        typeInto(1, "x")
        hideKeyboard()
        tap("Salvar")
        shot("04-form-sigla-error")
        typeInto(1, "nu", clear = true)
        checkKeyboard("form-sigla")
        hideKeyboard()
        tap("Saldo inicial")
        waitFor("OK")
        typeKeys("1", "2", "5", "0", "0")
        shot("05-balance-sheet")
        tap("OK")
        tap("Data do saldo")
        shot("06-date-dialog")
        back()
        shot("07-form-filled")
        tap("Salvar")
        waitFor("Nubank Teste")
        shot("08-created-in-list")
    }

    @Test
    fun b_list_states() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        shot("10-list-samples")
        if (exists("Arquivadas")) tap("Arquivadas")
        shot("11-list-archived-section")
    }

    @Test
    fun c_edit_and_discard() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        openDetail("Conta corrente")
        shot("20-detail-normal")
        tap("Editar conta")
        waitFor("Salvar")
        shot("21-edit-loaded")
        tap("Instituição")
        waitFor("Escolher a instituição")
        shot("22-institution-picker")
        typeInto(0, "brad")
        checkKeyboard("picker-search")
        shot("23-institution-picker-search")
        hideKeyboard()
        tap("Bradesco")
        shot("24-institution-chosen")
        typeInto(0, "Conta principal", clear = true)
        typeInto(1, "RF", clear = true)
        checkKeyboard("edit-sigla")
        shot("25-edit-sigla-taken-warning")
        hideKeyboard()
        shell("input swipe 360 1000 360 400 300")
        tap("Liquidar parcelas no dia 1")
        shot("26-edit-day1-on")
        tap("Liquidar parcelas no dia 1")
        tap(back)
        shot("27-discard-dialog-header-back")
        tap("Continuar editando")
        back()
        log("system back on a changed form -> discard dialog visible: ${exists("Descartar alterações?")}")
        shot("28-discard-dialog-system-back")
        tap("Descartar")
        waitFor("Saldo hoje")
        log("after discard the account name is still Conta corrente: ${exists("Conta corrente")}")
        tap("Editar conta")
        waitFor("Salvar")
        typeInto(0, "Outro nome", clear = true)
        hideKeyboard()
        backGesture()
        log("edge-swipe back on a changed form -> discard dialog visible: ${exists("Descartar alterações?")}")
        shot("29-discard-dialog-gesture")
    }

    @Test
    fun d_detail_actions() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        openDetail("Conta corrente")
        tap("Ajustar saldo")
        waitFor("Saldo real no banco")
        shot("30-adjust-sheet")
        typeKeys("5", "0")
        shot("31-adjust-typed")
        tap("Ajustar")
        waitFor("Saldo ajustado")
        shot("32-adjust-toast")
        tap("Desfazer")
        shot("33-adjust-undone")
        tap("Arquivar conta")
        waitFor("Conta arquivada")
        shot("34-archived-toast")
        tap(back)
        waitFor("Arquivadas")
        shot("35-list-after-archive")
        openDetail("Reserva da familia")
        shot("36-detail-outside-total-no-entries")
        tap("Excluir conta")
        waitFor("Excluir esta conta?")
        shot("37-delete-dialog")
        tap("Excluir")
        waitFor("Conta excluída")
        shot("38-delete-toast-undo")
        tap("Desfazer")
        waitFor("Reserva da familia")
        shot("39-list-after-undo-delete")
    }

    @Test
    fun e_dark() {
        setTheme(Theme.DARK)
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        shot("40-dark-list")
        openDetail("Conta corrente")
        shot("41-dark-detail")
        tap("Editar conta")
        waitFor("Salvar")
        shot("42-dark-edit")
    }

    @Test
    fun f_font13() {
        setFontScale(1.3f)
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        shot("50-font13-list")
        openDetail("Conta corrente")
        shot("51-font13-detail")
        tap("Editar conta")
        waitFor("Salvar")
        shot("52-font13-edit")
        typeInto(0, "Conta com nome longo de teste", clear = true)
        checkKeyboard("font13-name")
        shot("53-font13-keyboard")
    }

    @Test
    fun g_hidden_values() {
        setHideValues(true)
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        shot("60-hidden-list")
        openDetail("Conta corrente")
        shot("61-hidden-detail")
        tap("Ajustar saldo")
        waitFor("Saldo real no banco")
        shot("62-hidden-adjust")
    }

    @Test
    fun h_back_navigation() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        back()
        waitFor("Início")
        log("contas -> back: home tab selected = ${isSelected("Início")}, accounts list visible = ${exists("Conta corrente")}")
        shot("70-back-from-accounts-to-home")
        back()
        log("home -> back: activity state = ${scenario?.state}; resumed = ${resumedActivity()}")
        log("home -> back: still in the app = ${exists("Início")}")
        shot("71-back-from-home")
    }

    @Test
    fun i_state_kept() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        tap("Extrato")
        shot("72-other-tab")
        tap("Contas")
        waitFor("Conta corrente")
        log("back on Contas tab: list kept = ${exists("Conta corrente") && exists("Cartao Nubank")}")
        shot("73-accounts-tab-again")
        openDetail("Cartao Nubank")
        back()
        waitFor("Cartao Nubank")
        shot("74-back-from-detail")
        openNewForm()
        typeInto(0, "Em edicao")
        hideKeyboard()
        back()
        log("system back on a changed new form -> dialog: ${exists("Descartar alterações?")}")
        shot("75-new-form-discard-dialog")
        tap("Continuar editando")
        log("keep editing keeps the typed name: ${exists("Em edicao")}")
    }

    @Test
    fun j_rotation_and_recreation() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        openNewForm()
        typeInto(0, "Nubank Teste")
        typeInto(1, "nu")
        hideKeyboard()
        tap("Saldo inicial")
        waitFor("OK")
        typeKeys("1", "0", "0")
        tap("OK")
        shot("80-portrait-before")
        rotate(landscape = true)
        shot("81-landscape")
        log("landscape keeps name: ${exists("Nubank Teste")}, sigla: ${exists("NU")}")
        rotate(landscape = false)
        scenario?.recreate()
        SystemClockWait.pause()
        log("recreate keeps name: ${exists("Nubank Teste")}, sigla: ${exists("NU")}, state=${scenario?.state}")
        shot("82-after-recreate")
        tap("Saldo inicial")
        waitFor("OK")
        shot("83-sheet-after-recreate")
        rotate(landscape = true)
        shot("84-sheet-landscape")
        log("sheet in landscape: OK button visible = ${exists("OK")}")
        rotate(landscape = false)
    }

    @Test
    fun l_big_values_font13() {
        setFontScale(1.3f)
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        shot("100-big-list")
        openDetail("Cartao grande")
        shot("101-big-detail")
        tap("Ajustar saldo")
        waitFor("Saldo real no banco")
        shot("102-big-adjust")
        typeKeys("1", "2", "3", "4", "5", "6", "7", "8", "9")
        shot("103-big-adjust-typed")
        log("adjust button visible at 1.3x: ${exists("Ajustar")}")
    }

    @Test
    fun m_adjust_landscape_and_hidden() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        openDetail("Conta corrente")
        tap("Ajustar saldo")
        waitFor("Saldo real no banco")
        rotate(landscape = true)
        shot("110-adjust-landscape")
        log("landscape adjust: Cancelar=${exists("Cancelar")} Ajustar=${exists("Ajustar")}")
        rotate(landscape = false)
        back()
        setHideValues(true)
        tap("Ajustar saldo")
        waitFor("Saldo real no banco")
        shot("111-adjust-hidden-prefilled")
        typeKeys("7")
        shot("112-adjust-hidden-typed")
    }

    @Test
    fun k_keyboard() {
        seed { sampleBlock4Accounts() }
        openAccounts("Conta corrente")
        openNewForm()
        focusField(0)
        checkKeyboard("portrait-name")
        shot("90-kb-name")
        focusField(1)
        checkKeyboard("portrait-sigla")
        shot("91-kb-sigla")
        hideKeyboard()
        tap("Instituição")
        waitFor("Escolher a instituição")
        focusField(0)
        checkKeyboard("portrait-picker-search")
        shot("92-kb-picker")
        hideKeyboard()
        back()
        rotate(landscape = true)
        focusField(0)
        checkKeyboard("landscape-name")
        shot("93-kb-landscape-name")
        focusField(1)
        checkKeyboard("landscape-sigla")
        shot("94-kb-landscape-sigla")
        rotate(landscape = false)
    }
}

private object SystemClockWait {
    fun pause() = android.os.SystemClock.sleep(2500)
}
