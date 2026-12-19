package app.velor.visual

import android.os.SystemClock
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.junit.Test
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

class Bloco11bVisualTest : VisualTestBase("bloco11b") {

    private fun openExport() {
        launch()
        waitFor("Início")
        seed { sampleBlock7() }
        tap("Ajustes")
        waitFor("Exportar dados")
    }

    private fun newestBackup() = shell("ls -t /sdcard/Download").lines().first { it.startsWith("velor-2") }.trim()

    private fun waitPicker() {
        waitFor("Show roots", 15_000)
        if (!exists("Files in Downloads")) {
            tap("Show roots")
            waitFor("Downloads")
            tap("Downloads")
        }
    }

    private fun countTransactions(tag: String) = seed {
        log("$tag: ${get<FinancialTransactionRepository>().observeAll().first().size} transactions")
    }

    private fun exportToDevice() {
        tap("Exportar dados")
        waitFor("Gerar arquivo")
        shot("02-export-warning")
        tap("Gerar arquivo")
        waitFor("Salvar em…")
        shot("03-export-ready")
        tap("Salvar em…")
        waitFor("SAVE", 15_000)
        shot("04-system-save")
        tap("SAVE")
        waitFor("Arquivo salvo.", 15_000)
        shot("05-export-saved")
    }

    @Test
    fun a_settings_and_export() {
        openExport()
        shot("01-settings")
        exportToDevice()
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        shot("06-export-dark-large")
    }

    @Test
    fun b_roundtrip_and_states() {
        openExport()
        countTransactions("before")
        exportToDevice()
        back()
        seed { clearFinance() }
        countTransactions("after wipe")
        tap("Importar dados")
        waitFor("Escolher arquivo")
        shot("10-import-start")
        tap("Escolher arquivo")
        waitPicker()
        shot("11-system-open")
        val name = newestBackup()
        log("saved name: $name")
        tap(name)
        shot("12a-after-pick")
        waitFor("Importar", 15_000)
        shot("12-preview")
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        shot("13-preview-dark-large")
        setFontScale(1.0f)
        setTheme(Theme.AUTO)
        tap("Importar")
        waitFor("Importação concluída", 30_000)
        shot("14-result")
        countTransactions("after import")
        tap("Concluir")
        tap("Importar dados")
        waitFor("Escolher arquivo")
        tap("Escolher arquivo")
        waitPicker()
        tap(name)
        waitFor("Nada novo", 15_000)
        shot("15-nothing-new")
    }

    @Test
    fun c_errors_invalid_and_progress() {
        launch()
        waitFor("Início")
        seed { sampleBlock7() }
        tap("Ajustes")
        waitFor("Importar dados")
        tap("Importar dados")
        waitFor("Escolher arquivo")
        tap("Escolher arquivo")
        waitPicker()
        tap("velor-bad-rows.zip")
        waitFor("Nada foi importado", 15_000)
        shot("20-errors")
        tap("Escolher outro arquivo")
        waitPicker()
        tap("not-a-backup.zip")
        waitFor("Este não é um backup válido", 15_000)
        shot("21-invalid")
        tap("Escolher outro arquivo")
        waitPicker()
        back()
        waitFor("Escolher outro arquivo")
        shot("22-cancelled-keeps-state")
    }

    @Test
    fun d_progress() {
        launch()
        waitFor("Início")
        seed { sampleBlock7() }
        loadKoinModules(
            module {
                factory {
                    val real = get<FinanceDataRepository>()
                    val slow = object : FinanceDataRepository by real {
                        override suspend fun <R> importData(
                            owner: StorageOwner,
                            decide: (FinanceSnapshot) -> ImportDecision<R>,
                        ): R? {
                            delay(8_000)
                            return real.importData(owner, decide)
                        }
                    }
                    ApplyFinanceImportUseCase(
                        get<TransactionSeriesRepository>(), slow, get<FinanceClock>(),
                        CompleteMonthlyOccurrencesUseCase(get(), get(), get<IdGenerator>()), Dispatchers.Default,
                    )
                }
            },
        )
        tap("Ajustes")
        waitFor("Importar dados")
        tap("Importar dados")
        waitFor("Escolher arquivo")
        tap("Escolher arquivo")
        waitPicker()
        val name = newestBackup()
        tap(name)
        waitFor("Importar", 15_000)
        tap("Importar")
        SystemClock.sleep(1_500)
        shot("30-progress")
        back()
        shot("31-back-consumed")
        waitFor("Importação concluída", 30_000)
    }
}
