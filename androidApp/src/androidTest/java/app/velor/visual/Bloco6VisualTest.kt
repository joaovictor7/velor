package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.ui.resources.Res
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.ok
import app.velor.core.ui.resources.try_again
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlin.time.Instant
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.context.loadKoinModules
import org.koin.core.qualifier.named
import org.koin.dsl.module

class Bloco6VisualTest : VisualTestBase("bloco6") {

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

    private fun openLaunch() {
        launch()
        waitFor("Início")
        tap("Lançar")
        waitFor("Quanto saiu")
        repeat(10) { if (exists("Lançamento salvo")) Thread.sleep(1_000) }
    }

    private fun logTransactions(tag: String) = seed {
        val list = get<FinancialTransactionRepository>().observeAll().first()
        log("$tag: " + list.joinToString { "${it.id}=${it.amountCents}/${it.type}/acc=${it.accountId}/cat=${it.categoryId}/settled=${it.settledOn}" })
    }

    @Test
    fun a_expense_and_validation() {
        seed { sampleBlock6() }
        openLaunch()
        shot("01-expense-empty")
        tap("Continuar")
        shot("02-zero-amount-error")
        typeKeys("4", "5", "0", "0")
        shot("03-expense-amount")
        tap("Continuar")
        shot("04-expense-rows")
        tap("Salvar")
        shot("04b-category-missing-error")
        tap("Categoria")
        waitFor("Nova categoria")
        shot("05-category-picker")
        tap("Alimentação")
        tap("Conta")
        waitFor("Carteira")
        shot("06-account-picker")
        tap("Carteira")
        focusField(0)
        type("mercado")
        hideKeyboard()
        shot("07-filled")
        tap("Salvar")
        waitFor("Lançamento salvo")
        shot("08-saved-toast")
        logTransactions("after save")
        tap("Desfazer")
        logTransactions("after undo")
    }

    @Test
    fun b_income_transfer_and_date() {
        seed { sampleBlock6() }
        openLaunch()
        tap("Entrada")
        waitFor("Quanto entrou")
        typeKeys("1", "0", "0", "0", "0")
        shot("10-income")
        tap("Transferir")
        waitFor("Quanto transferir")
        tap("Continuar")
        shot("11-transfer-two-accounts")
        tap("De")
        waitFor("Conta de origem")
        shot("12-transfer-from-picker")
        tap("Carteira")
        shot("13-transfer-after-from")
        tap("Inverter contas")
        shot("14-transfer-swapped")
        tap("Outra data")
        shot("15-date-dialog")
        back()
        tap("Ontem")
        shot("16-yesterday")
    }

    @Test
    fun c_create_category_and_return() {
        seed { sampleBlock6() }
        openLaunch()
        typeKeys("1", "0", "0")
        tap("Continuar")
        tap("Categoria")
        waitFor("Nova categoria")
        tap("Nova categoria")
        waitFor("Salvar")
        typeInto(0, "Pets zoo")
        hideKeyboard()
        shot("20-category-form")
        tap("Salvar")
        waitFor("Quanto saiu")
        shot("21-back-with-new-category")
        log("new category selected: ${exists("Pets zoo")}")
    }

    @Test
    fun d_edit_duplicate_and_series() {
        seed { sampleBlock6() }
        loadKoinModules(
            module {
                factory<SettingsEntryProvider>(named("b6_edit")) {
                    object : SettingsEntryProvider {
                        override val entries = listOf(
                            SettingsEntry(Res.string.ok, TransactionEditNavKey(transactionId = "b6-t1"), 90),
                            SettingsEntry(Res.string.cancel, TransactionEditNavKey(duplicateOfId = "b6-t1"), 91),
                            SettingsEntry(Res.string.try_again, TransactionEditNavKey(transactionId = "b6-s1"), 92),
                        )
                    }
                }
            },
        )
        launch()
        waitFor("Início")
        tap("Ajustes")
        waitFor("Versão")
        tap("OK")
        waitFor("Salvar")
        shot("30-edit")
        tap("42,50")
        typeKeys("9", "9", "0", "0")
        tap("Continuar")
        tap("Salvar")
        waitFor("Lançamento salvo")
        shot("31-edit-saved")
        logTransactions("after edit")
        tap("Desfazer")
        logTransactions("after undo edit")
        waitFor("Versão")
        tap("Cancelar")
        waitFor("Salvar")
        shot("32-duplicate")
        tap("Fechar")
        waitFor("Versão")
        tap("Tente novamente")
        waitFor("Parcelas, repetições e ajustes de saldo não podem ser editados aqui.")
        shot("33-series-not-editable")
    }

    @Test
    fun e_no_accounts() {
        seed { sampleBlock6(); clearFinance() }
        openLaunch2()
        shot("40-no-accounts")
    }

    private fun openLaunch2() {
        launch()
        waitFor("Início")
        tap("Lançar")
        waitFor("Crie uma conta primeiro")
    }

    @Test
    fun f_dark_large_font() {
        seed { sampleBlock6() }
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        openLaunch()
        shot("50-dark-1-3x-keypad")
        tap("Continuar")
        shot("51-dark-1-3x-rows")
    }

    @Test
    fun g_landscape_with_keyboard() {
        seed { sampleBlock6() }
        openLaunch()
        rotate(true)
        shot("60-landscape")
        shell("input swipe 640 650 640 100 300")
        shell("input swipe 640 650 640 100 300")
        shot("61-landscape-scrolled")
        runCatching {
            focusField(0)
            type("mercado")
            checkKeyboard("landscape-description")
            shot("62-landscape-keyboard")
        }.onFailure { log("landscape: description field not reachable: ${it.message}") }
    }

    @Test
    fun h_transfer_with_three_accounts() {
        seed {
            sampleBlock6()
            val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
            get<FinancialAccountRepository>().upsert(
                FinancialAccount(
                    id = "b6-c", name = "Cartao", sigla = "CA", kind = AccountKind.CHECKING, openingBalanceCents = 0L,
                    openingDate = LocalDate(2026, 6, 1), createdAt = now, updatedAt = now,
                ),
            )
        }
        openLaunch()
        tap("Transferir")
        waitFor("Quanto transferir")
        typeKeys("2", "5", "0", "0")
        tap("Continuar")
        shot("70-transfer-three-accounts-empty-destination")
        tap("Salvar")
        shot("71-transfer-destination-error")
        tap("Para")
        waitFor("Conta de destino")
        shot("72-destination-picker")
        tap("Carteira")
        shot("73-destination-chosen")
        tap("Salvar")
        waitFor("Lançamento salvo")
        logTransactions("transfer saved")
    }

    @Test
    fun i_account_error_on_save() {
        seed { sampleBlock6() }
        openLaunch()
        typeKeys("1", "0", "0")
        tap("Continuar")
        tap("Categoria")
        waitFor("Nova categoria")
        tap("Alimentação")
        seed {
            val repository = get<FinancialAccountRepository>()
            val account = repository.get("b6-a")!!
            repository.upsert(account.copy(archivedAt = Instant.fromEpochMilliseconds(1_781_000_000_000)))
        }
        tap("Salvar")
        shot("80-account-error")
    }

    @Test
    fun j_create_account_and_return() {
        seed { sampleBlock6(); clearFinance() }
        launch()
        waitFor("Início")
        tap("Lançar")
        waitFor("Crie uma conta primeiro")
        tap("Nova conta")
        waitFor("Salvar")
        typeInto(0, "Conta nova")
        typeInto(1, "CN")
        hideKeyboard()
        shot("90-account-form")
        tap("Salvar")
        waitFor("Quanto saiu")
        shot("91-back-on-launch-with-account")
    }

    @Test
    fun k_keyboard_open_and_closed() {
        seed { sampleBlock6() }
        openLaunch()
        shot("95-amount-keypad-continue")
        typeKeys("1", "2", "0", "0")
        tap("Continuar")
        shot("96-rows-keyboard-closed")
        focusField(0)
        type("padaria")
        checkKeyboard("portrait-description")
        shot("97-description-keyboard-open")
        hideKeyboard()
        shot("98-description-keyboard-closed")
    }
}
