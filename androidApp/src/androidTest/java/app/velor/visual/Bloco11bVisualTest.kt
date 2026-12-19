package app.velor.visual

import android.app.Activity
import android.app.Instrumentation
import android.content.ContentValues
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.exchange.ExportResult
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Test
import org.koin.core.Koin
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.time.Instant

/**
 * Export and import of the finance data through the real screens. The system document picker is answered by the test
 * with content URIs of its own (MediaStore Downloads, owned by the app), so reading the URI, the preview, the
 * confirmation, the write to the real database and the result screen are the real app path.
 */
class Bloco11bVisualTest : VisualTestBase("bloco11b-prova") {

    private val resolver get() = targetContext.contentResolver
    private val created = mutableListOf<Uri>()
    private var monitor: Instrumentation.ActivityMonitor? = null
    private val later = Instant.fromEpochMilliseconds(1_781_500_000_000)

    @After
    fun cleanUp() {
        monitor?.let { instrumentation.removeMonitor(it) }
        unfreezeRotation()
        created.forEach { runCatching { resolver.delete(it, null, null) } }
        runCatching { resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, "_display_name LIKE 'velor-%' OR _display_name = 'not-a-backup.zip'", null) }
    }

    // ---------- the system picker, answered by the test ----------

    private fun putDownload(name: String, bytes: ByteArray): Uri {
        runCatching { resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, "_display_name = ?", arrayOf(name)) }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/")
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)) { "no uri for $name" }
        resolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
        created += uri
        return uri
    }

    private fun readUri(uri: Uri): ByteArray = resolver.openInputStream(uri)!!.use { it.readBytes() }

    private fun answer(action: String, result: Instrumentation.ActivityResult) {
        monitor?.let { instrumentation.removeMonitor(it) }
        val filter = IntentFilter(action).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            addDataType("*/*")
            addDataType("application/zip")
        }
        monitor = instrumentation.addMonitor(filter, result, true)
    }

    private fun answerOpen(uri: Uri) =
        answer(Intent.ACTION_OPEN_DOCUMENT, Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))

    private fun answerCancel() =
        answer(Intent.ACTION_OPEN_DOCUMENT, Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))

    private fun answerSave(uri: Uri) =
        answer(Intent.ACTION_CREATE_DOCUMENT, Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))

    private fun hits() = monitor?.hits ?: -1

    // ---------- data ----------

    private fun newDevice() {
        scenario?.close()
        scenario = null
        VisualHarness.wipeDatabaseForNewDevice()
        launch()
        waitFor("Início")
        SystemClock.sleep(1_500)
    }

    /** Renamed categories, a custom one, and a monthly occurrence deleted with "só esta". */
    private suspend fun Koin.sampleExchangeExtras() {
        val categories = get<CategoryRepository>()
        val transactions = get<FinancialTransactionRepository>()
        val all = categories.observeAll().first()
        val expense = all.first { it.systemKey != null && it.flow == CategoryFlow.EXPENSE && !it.isProtected }
        val income = all.first { it.systemKey != null && it.flow == CategoryFlow.INCOME && !it.isProtected }
        categories.upsert(expense.copy(name = "Supermercado e feira", updatedAt = later))
        categories.upsert(income.copy(name = "Renda principal", updatedAt = later))
        categories.upsert(
            Category(id = "b11b-pets", name = "Pets", sigla = "ZP", flow = CategoryFlow.EXPENSE, createdAt = later, updatedAt = later),
        )
        transactions.get("b7-t1")?.let { transactions.upsert(it.copy(categoryId = "b11b-pets", updatedAt = later)) }
        get<TransactionSeriesRepository>()
            .apply(SeriesWrite(series = null, deletedTransactionIds = setOf("b7-t9"), at = later))
    }

    private fun seedOriginal() {
        newDevice()
        seed {
            sampleBlock7()
            sampleExchangeExtras()
            // what the app does on opening and after an import: the monthly generator fills the horizon
            get<CompleteMonthlyOccurrencesUseCase>()()
        }
        SystemClock.sleep(1_000)
    }

    private fun exportBytes(): ByteArray {
        var bytes = ByteArray(0)
        seed {
            val result = get<ExportFinanceDataUseCase>()()
            bytes = (result as ExportResult.Ready).data.bytes
        }
        return bytes
    }

    private suspend fun Koin.dump(): Pair<Map<String, List<String>>, List<String>> {
        val snapshot = get<FinanceDataRepository>().readSnapshot()
        val zero = Instant.fromEpochMilliseconds(0)
        val live = snapshot.live()
        val content = mapOf(
            "accounts" to live.accounts.map { it.value.copy(createdAt = zero, updatedAt = zero).toString() }.sorted(),
            "categories" to live.categories.map { it.value.copy(createdAt = zero, updatedAt = zero).toString() }.sorted(),
            "series" to live.series.map { it.value.copy(createdAt = zero, updatedAt = zero).toString() }.sorted(),
            "transactions" to live.transactions.map { it.value.copy(createdAt = zero, updatedAt = zero).toString() }.sorted(),
            "deletedOccurrences" to snapshot.transactions
                .filter { it.deletedAt != null && it.value.seriesId != null && it.value.occurrenceMonth != null }
                .map { "${it.value.id}|${it.value.seriesId}|${it.value.occurrenceMonth}" }.sorted(),
        )
        val stamps = live.accounts.map { "A ${it.value.id} ${it.value.createdAt} ${it.value.updatedAt}" } +
            live.categories.map { "C ${it.value.id} ${it.value.createdAt} ${it.value.updatedAt}" } +
            live.series.map { "S ${it.value.id} ${it.value.createdAt} ${it.value.updatedAt}" } +
            live.transactions.map { "T ${it.value.id} ${it.value.createdAt} ${it.value.updatedAt}" }
        return content to stamps.sorted()
    }

    private fun dumpDb(): Pair<Map<String, List<String>>, List<String>> {
        lateinit var out: Pair<Map<String, List<String>>, List<String>>
        seed { out = dump() }
        return out
    }

    private fun logCounts(tag: String, db: Map<String, List<String>>) =
        log("$tag: " + db.entries.joinToString { "${it.key}=${it.value.size}" })

    private fun diff(before: Map<String, List<String>>, after: Map<String, List<String>>): List<String> =
        before.keys.flatMap { key ->
            val a = before.getValue(key)
            val b = after.getValue(key)
            (a - b.toSet()).map { "MISSING AFTER [$key] $it" } + (b - a.toSet()).map { "EXTRA AFTER [$key] $it" }
        }

    // ---------- zip fixtures ----------

    private fun readZip(bytes: ByteArray): LinkedHashMap<String, ByteArray> {
        val files = LinkedHashMap<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                files[entry.name] = zip.readBytes()
            }
        }
        return files
    }

    private fun writeStoredZip(files: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, content) ->
                val entry = ZipEntry(name).apply {
                    method = ZipEntry.STORED
                    size = content.size.toLong()
                    compressedSize = content.size.toLong()
                    crc = CRC32().also { it.update(content) }.value
                    time = 0
                }
                zip.putNextEntry(entry)
                zip.write(content)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun badRows(good: ByteArray): ByteArray {
        val files = readZip(good)
        val name = files.keys.first { it.endsWith("lancamentos.csv") }
        val lines = files.getValue(name).decodeToString().split("\r\n").toMutableList()
        val header = lines[0].removePrefix("\uFEFF").split(';')
        fun edit(line: Int, column: String, value: String) {
            val cells = lines[line].split(';').toMutableList()
            cells[header.indexOf(column)] = value
            lines[line] = cells.joinToString(";")
        }
        edit(1, "amount_cents", "12,50")
        edit(2, "date", "19/12/2026")
        edit(3, "type", "XYZ")
        files[name] = lines.joinToString("\r\n").encodeToByteArray()
        return writeStoredZip(files)
    }

    // ---------- navigation helpers ----------

    private fun shotTabs(prefix: String) {
        tap("Início")
        shot("$prefix-inicio")
        tap("Extrato")
        shot("$prefix-extrato")
        tap("Contas")
        shot("$prefix-contas")
        tap("Início")
    }

    private fun openImport() {
        tap("Ajustes")
        waitFor("Importar dados")
        tap("Importar dados")
        waitFor("Escolher arquivo")
    }

    private fun pickAndPreview(uri: Uri) {
        answerOpen(uri)
        tap("Escolher arquivo")
        waitFor("Novos", 20_000)
        log("picker answered by the test: hits=${hits()}")
    }

    /** The confirm button sits below a long preview: scroll to the end, then touch the exact "Importar" button. */
    private fun scrollToEnd() {
        repeat(2) {
            shell("input swipe 360 1000 360 250 300")
            SystemClock.sleep(600)
        }
    }

    private fun confirmImport() {
        scrollToEnd()
        tap("Importar")
    }

    private fun exportThroughApp(prefix: String): Uri {
        val target = putDownload("velor-2026-12-19.zip", ByteArray(0))
        answerSave(target)
        tap("Exportar dados")
        waitFor("Gerar arquivo")
        shot("$prefix-export-warning")
        tap("Gerar arquivo")
        waitFor("Exclusões registradas")
        shot("$prefix-export-ready")
        if (!exists("Salvar em…")) {
            log("Salvar em… is not visible after generating: scrolling")
            shell("input swipe 360 1000 360 300 250")
            SystemClock.sleep(700)
            shot("$prefix-export-ready-scrolled")
        }
        waitFor("Salvar em…", 5_000)
        tap("Salvar em…")
        waitFor("Arquivo salvo.", 15_000)
        log("save answered by the test: hits=${hits()}, size=${readUri(target).size}")
        shot("$prefix-export-saved")
        return target
    }

    private fun shareCopies() = File(targetContext.cacheDir, "velor-share").list()?.toList().orEmpty()

    // ---------- tests ----------

    @Test
    fun a_export_save_and_share_copy() {
        seedOriginal()
        tap("Ajustes")
        waitFor("Exportar dados")
        shot("01-settings")
        val saved = exportThroughApp("02")
        val files = readZip(readUri(saved))
        log("saved zip entries: ${files.keys}")
        check(files.keys.map { it.substringAfterLast('/') }.toSet() ==
            setOf("contas.csv", "categorias.csv", "lancamentos.csv", "repeticoes.csv")) { "unexpected zip entries ${files.keys}" }
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        shot("03-export-dark-large")
        setFontScale(1.0f)
        setTheme(Theme.LIGHT)
        log("share copies before sharing: ${shareCopies()}")
        shell("input swipe 360 1000 360 300 250")
        SystemClock.sleep(700)
        shot("03b-export-back-to-normal")
        shell("input swipe 360 800 360 200 600")
        SystemClock.sleep(700)
        shot("03c-second-swipe")
        log("Compartilhar visible after font went back to normal and two swipes: ${exists("Compartilhar")}")
        tap("Compartilhar")
        SystemClock.sleep(2_000)
        shot("04-share-sheet")
        log("share copies while the sheet is open: ${shareCopies()}")
        back()
        waitFor("Exportar dados")
        log("share copies after closing the sheet (screen still open): ${shareCopies()}")
        back()
        waitFor("Exportar dados")
        SystemClock.sleep(500)
        val left = shareCopies()
        log("share copies after leaving the export screen: $left")
        check(left.isEmpty()) { "share copy still in cache: $left" }
    }

    @Test
    fun b_roundtrip_used_to_new_device() {
        seedOriginal()
        val (before, beforeStamps) = dumpDb()
        logCounts("original", before)
        shotTabs("10-before")
        tap("Ajustes")
        waitFor("Exportar dados")
        val saved = exportThroughApp("11")
        val exported = readUri(saved)
        back()
        // new device: wipe everything, open the app as new (default categories seeded by the app)
        newDevice()
        val (fresh, _) = dumpDb()
        logCounts("new device", fresh)
        shotTabs("12-new-device")
        openImport()
        shot("13-import-start")
        pickAndPreview(putDownload("velor-2026-12-19.zip", exported))
        shot("14-preview")
        confirmImport()
        waitFor("Importação concluída", 30_000)
        shot("15-result")
        scrollToEnd()
        tap("Concluir")
        waitFor("Importar dados")
        SystemClock.sleep(1_000)
        val (after, afterStamps) = dumpDb()
        logCounts("after import", after)
        val differences = diff(before, after)
        log("DB differences: ${differences.size}")
        differences.forEach { log(it) }
        val stampDiff = (beforeStamps - afterStamps.toSet()).size
        log("timestamp lines that differ (created/updated): $stampDiff of ${beforeStamps.size}")
        (beforeStamps - afterStamps.toSet()).take(6).forEach { log("  was $it") }
        (afterStamps - beforeStamps.toSet()).take(6).forEach { log("  now $it") }
        back()
        waitFor("Início")
        shotTabs("16-after")
        // the deleted monthly occurrence did not come back
        val month = after.getValue("deletedOccurrences")
        log("deleted occurrences after import: $month")
        check(differences.isEmpty()) { "round trip changed the database: ${differences.take(5)}" }
    }

    @Test
    fun c_import_states_errors_invalid_large_unreadable_nothing_new() {
        seedOriginal()
        val good = exportBytes()
        val goodUri = putDownload("velor-2026-12-19.zip", good)
        val badUri = putDownload("velor-bad-rows.zip", badRows(good))
        val invalidUri = putDownload("not-a-backup.zip", "this is not a zip file".encodeToByteArray())
        val bigUri = putDownload("velor-2026-12-19-large.zip", ByteArray(16 * 1024 * 1024 + 1024))
        val goneUri = Uri.parse("content://media/external/downloads/987654321")
        tap("Ajustes")
        openImport()
        // cancelling the picker changes nothing
        answerCancel()
        tap("Escolher arquivo")
        SystemClock.sleep(1_000)
        log("cancel answered: hits=${hits()}, still on start=${exists("Escolher arquivo")}")
        shot("20-cancelled-at-start")
        // errors with the line
        answerOpen(badUri)
        tap("Escolher arquivo")
        waitFor("Nada foi importado", 15_000)
        shot("21-errors-with-lines")
        // cancelling keeps the screen that was there
        answerCancel()
        tap("Escolher outro arquivo")
        SystemClock.sleep(1_000)
        log("cancel on errors: hits=${hits()}, errors still shown=${exists("Nada foi importado")}")
        shot("22-cancelled-keeps-errors")
        answerOpen(invalidUri)
        tap("Escolher outro arquivo")
        waitFor("Este não é um backup válido", 15_000)
        shot("23-invalid-file")
        answerOpen(bigUri)
        tap("Escolher outro arquivo")
        waitFor("Arquivo grande demais", 20_000)
        shot("24-too-large")
        answerOpen(goneUri)
        tap("Escolher outro arquivo")
        waitFor("Não foi possível ler o arquivo", 15_000)
        shot("25-unreadable")
        answerOpen(goodUri)
        tap("Escolher outro arquivo")
        waitFor("Nada novo", 20_000)
        shot("26-nothing-new")
        setTheme(Theme.DARK)
        setFontScale(1.3f)
        shot("27-nothing-new-dark-large")
    }
}
