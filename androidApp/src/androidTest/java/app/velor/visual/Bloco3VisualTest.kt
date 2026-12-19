package app.velor.visual

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.repository.FinanceStorageState
import org.junit.Test

/**
 * Visual pass over the signed-in shell of block 3 (tabs, settings, sign-out dialog, database states). It records
 * screenshots and accessibility dumps and does not judge them: the review reads the output.
 * Run: see "Verificação visual" in ~/.claude/plans/velor-test-handoff.md.
 */
class Bloco3VisualTest : VisualTestBase("bloco3") {

    private val tabs = listOf("Início", "Extrato", "Análises", "Contas")

    private fun walkTabs(prefix: String) {
        waitFor("Início")
        tabs.forEachIndexed { index, tab ->
            tap(tab)
            shot("$prefix-tab${index + 1}-${tab.lowercase().replace("í", "i").replace("á", "a")}")
        }
        tap("Início")
    }

    private fun settingsAndDialog(prefix: String) {
        tap("Ajustes")
        waitFor("Aparência")
        shot("$prefix-settings")
        tap("Sair da conta")
        waitFor("Sair da conta?")
        shot("$prefix-signout-dialog")
        tap("Cancelar")
        back()
    }

    @Test
    fun light() {
        seed { sampleAccounts() }
        launch()
        walkTabs("light")
        settingsAndDialog("light")
        waitFor("Início")
        shot("light-after-back")
    }

    @Test
    fun dark() {
        setTheme(Theme.DARK)
        launch()
        walkTabs("dark")
        settingsAndDialog("dark")
    }

    @Test
    fun hiddenValues() {
        setHideValues(true)
        launch()
        waitFor("Início")
        shot("hidden-home")
        tap("Ajustes")
        waitFor("Aparência")
        shot("hidden-settings")
    }

    @Test
    fun largeFont() {
        setFontScale(1.3f)
        launch()
        walkTabs("font13")
        settingsAndDialog("font13")
        setTheme(Theme.DARK)
    }

    @Test
    fun largeFontDark() {
        setFontScale(1.3f)
        setTheme(Theme.DARK)
        launch()
        waitFor("Início")
        shot("font13-dark-home")
        tap("Ajustes")
        waitFor("Aparência")
        shot("font13-dark-settings")
    }

    @Test
    fun english() {
        shell("cmd locale set-app-locales ${targetContext.packageName} --locales en-US")
        launch()
        waitFor("Home")
        shot("en-home")
        tap("Settings")
        waitFor("Appearance")
        shot("en-settings")
    }

    @Test
    fun databaseLoading() {
        VisualHarness.useFakeStorage(FinanceStorageState.Opening)
        launch()
        waitFor("Abrindo seus dados")
        shot("db-loading")
        setTheme(Theme.DARK)
        shot("db-loading-dark")
    }

    @Test
    fun databaseFailed() {
        val fake = VisualHarness.useFakeStorage(FinanceStorageState.Failed)
        launch()
        waitFor("Não foi possível abrir seus dados")
        shot("db-failed")
        tap("Tente novamente")
        log("failed: retry calls=${fake.retryCalls}")
        setFontScale(1.3f)
        shot("db-failed-after-retry")
    }

    @Test
    fun databaseUnreadable() {
        VisualHarness.makeDatabaseUnreadable()
        launch()
        waitFor("Começar vazio")
        shot("db-unreadable")
        tap("Começar vazio")
        waitFor("Começar com o app vazio?")
        shot("db-unreadable-confirm")
        tap("Cancelar")
        shot("db-unreadable-after-cancel")
        tap("Começar vazio")
        waitFor("Começar com o app vazio?")
        // The confirm label equals the screen action, so the dialog window is the one on top.
        tap("Começar vazio")
        waitFor("Início")
        shot("db-unreadable-recovered")
    }

    @Test
    fun signOut() {
        launch()
        waitFor("Início")
        tap("Ajustes")
        waitFor("Aparência")
        tap("Sair da conta")
        waitFor("Sair da conta?")
        tap("Sair")
        SystemClockSleep.sleep()
        shot("signout-after")
    }

    @Test
    fun navigation() {
        launch()
        waitFor("Contas")
        tap("Contas")
        log("nav: Contas selected before recreate=${isSelected("Contas")}")
        scenario!!.recreate()
        waitFor("Contas")
        shot("nav-recreate-contas")
        log("nav: after recreate selected=${tabs.associateWith { isSelected(it) }}")
        log("nav: settings button on Contas tab=${exists("Ajustes")}")
        tap("Início")
        tap("Ajustes")
        waitFor("Aparência")
        scenario!!.recreate()
        waitFor("Aparência")
        shot("nav-recreate-settings")
        shell("input keyevent KEYCODE_BACK")
        android.os.SystemClock.sleep(1500)
        log("nav: after one shell BACK following recreate: settings=${exists("Aparência")} root=${exists("Contas")} state=${scenario!!.state}")
        shot("nav-back-after-recreate")
        waitFor("Início")
        shot("nav-back-from-settings")
        log("nav: after back from settings selected=${tabs.associateWith { isSelected(it) }}")
        back()
        log("nav: after back on Contas tab selected=${tabs.associateWith { isSelected(it) }} state=${scenario!!.state}")
        shot("nav-back-from-contas")
    }
}

private object SystemClockSleep {
    fun sleep() = android.os.SystemClock.sleep(2500)
}
