package app.velor.visual

import app.velor.core.domain.enums.Theme
import org.junit.After
import org.junit.Before
import org.junit.Test

class Bloco5VisualTest : VisualTestBase("bloco5") {

    private val back = "Voltar para a tela anterior"

    private companion object {
        const val SETTLE_MS = 1_000L
    }

    @Before
    fun prepare() {
        showKeyboardWithoutHardware()
    }

    @After
    fun cleanUp() {
        unfreezeRotation()
        shell("settings put secure show_ime_with_hard_keyboard 0")
    }

    private fun openSettings() {
        launch()
        waitFor("Início")
        tap("Ajustes")
        waitFor("Versão")
    }

    private fun openCategories() {
        openSettings()
        tap("Categorias")
        waitFor("Alimentação")
    }

    private fun openCategory(name: String) {
        if (!exists(name)) {
            shell("input swipe 360 1000 360 400 300")
            Thread.sleep(SETTLE_MS)
        }
        tap(name)
    }

    @Test
    fun a_settings_row_and_list() {
        seed { sampleBlock5Categories() }
        openSettings()
        shot("01-settings-with-row")
        tap("Categorias")
        waitFor("Alimentação")
        shot("02-list-expense")
        tap("Entradas")
        waitFor("Salário")
        shot("03-list-income")
    }

    @Test
    fun b_create_with_repeated_sigla() {
        seed { sampleBlock5Categories() }
        openCategories()
        tap("Nova categoria")
        waitFor("Salvar")
        shot("10-form-new")
        typeInto(0, "Cartao de mercado")
        checkKeyboard("form-name")
        shot("11-sigla-suggested")
        typeInto(1, "al", clear = true)
        hideKeyboard()
        shot("12-sigla-repeated-blocked")
        tap("Salvar")
        log("save with repeated sigla keeps the form open: ${exists("Salvar")}")
        typeInto(1, "cm", clear = true)
        hideKeyboard()
        tap("Salvar")
        waitFor("Cartao de mercado")
        shot("13-created-in-list")
    }

    @Test
    fun c_edit_flow_lock_and_discard() {
        seed { sampleBlock5Categories() }
        openCategories()
        openCategory("Viagens")
        waitFor("Salvar")
        shot("20-edit-with-entries-flow-locked")
        typeInto(0, "Viagens longas", clear = true)
        hideKeyboard()
        tap(back)
        shot("21-discard-dialog")
        tap("Continuar editando")
        tap("Salvar")
        waitFor("Viagens longas")
        shot("22-edited-in-list")
        openCategory("Outros")
        waitFor("Salvar")
        shot("23-protected-others")
    }

    @Test
    fun d_delete_and_undo() {
        seed { sampleBlock5Categories() }
        openCategories()
        openCategory("Pets")
        waitFor("Excluir categoria")
        tap("Excluir categoria")
        waitFor("Excluir esta categoria?")
        shot("30-delete-confirm-no-entries")
        tap("Cancelar")
        back()
        waitFor("Alimentação")
        openCategory("Viagens")
        waitFor("Excluir categoria")
        tap("Excluir categoria")
        waitFor("Excluir esta categoria?")
        shot("31-delete-confirm-2-entries")
        tap("Excluir")
        waitFor("Categoria excluída")
        shot("32-deleted-toast")
        tap("Desfazer")
        shot("33-undone")
        log("category is back after undo: ${exists("Viagens")}")
    }

    @Test
    fun e_dark_and_large_font() {
        seed { sampleBlock5Categories() }
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        openCategories()
        shot("40-list-dark-1-3x")
        openCategory("Viagens")
        waitFor("Salvar")
        shot("41-edit-dark-1-3x")
        tap("Excluir categoria")
        waitFor("Excluir esta categoria?")
        shot("42-delete-confirm-dark-1-3x")
    }
}
