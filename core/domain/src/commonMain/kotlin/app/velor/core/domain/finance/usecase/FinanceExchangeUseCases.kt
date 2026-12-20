package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.exchange.ExportResult
import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.ImportIssue
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.core.domain.finance.exchange.ImportPreview
import app.velor.core.domain.finance.exchange.ImportResult
import app.velor.core.domain.finance.exchange.ImportSummary
import app.velor.core.domain.finance.exchange.ImportWrites
import app.velor.core.domain.finance.exchange.IssueLog
import app.velor.core.domain.finance.exchange.encodeExport
import app.velor.core.domain.finance.exchange.exportContent
import app.velor.core.domain.finance.exchange.parseImport
import app.velor.core.domain.finance.exchange.planImport
import app.velor.core.domain.finance.exchange.readsBackAs
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlin.time.Instant

/**
 * Builds the zip with the four CSV files from every live row, read in one transaction while series changes and the
 * monthly generator wait, then reads the zip back against an empty database: a file that does not read back identical
 * (or is over the size limit) is never handed out ([ExportResult.Failed]); neither is a file that would leave out rows
 * that could not be read. Throws `FinanceStorageUnavailableException`
 * when the database is not ready.
 */
class ExportFinanceDataUseCase(
    private val series: TransactionSeriesRepository,
    private val data: FinanceDataRepository,
    private val clock: FinanceClock,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(): ExportResult {
        val snapshot = series.exclusively { data.readSnapshot() }
        if (snapshot.unreadRecords > 0) {
            return ExportResult.Failed(listOf(ImportIssue(null, null, null, ImportIssueReason.UnreadRecords)), 1)
        }
        val today = clock.today()
        val now = clock.now()
        return withContext(dispatcher) {
            val content = exportContent(snapshot)
            val (exported, bytes) = encodeExport(content, today)
            val log = IssueLog()
            if (readsBackAs(content, bytes, now, log)) {
                ExportResult.Ready(exported)
            } else {
                if (log.total == 0) log.add(ImportIssue(null, null, null, ImportIssueReason.NotReadBack))
                ExportResult.Failed(log.items, log.total)
            }
        }
    }
}

/**
 * First step of the import: reads and validates [bytes] (the zip) against the database and says what applying it
 * would do, without writing anything. A preview with issues cannot be applied.
 */
class PrepareFinanceImportUseCase(
    private val data: FinanceDataRepository,
    private val clock: FinanceClock,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(bytes: ByteArray): ImportPreview {
        val snapshot = data.readSnapshot()
        val now = clock.now()
        return withContext(dispatcher) { buildPreview(bytes, snapshot, now) }
    }
}

internal fun buildPreview(bytes: ByteArray, snapshot: FinanceSnapshot, now: Instant): ImportPreview {
    val log = IssueLog()
    val result = parseImport(bytes, now, log)
    val parsed = result.parsed
    val summary = if (parsed != null) planImport(parsed, snapshot, now, log).summary else ImportSummary()
    return ImportPreview(
        summary, log.items, log.total, result.ignoredEntries, result.ignoredColumns, parsed, snapshot.owner,
    )
}

/**
 * Second step: applies the file of [ImportPreview] in one transaction that first plans again against what the
 * database holds at that moment, so a change since the preview is accounted for
 * ([ImportResult.Imported.changedSincePreview]) and any issue found then writes nothing ([ImportResult.Rejected]).
 * Runs with series changes and the monthly generator waiting, and completes the monthly occurrences afterwards, as
 * when the app opens.
 */
class ApplyFinanceImportUseCase(
    private val series: TransactionSeriesRepository,
    private val data: FinanceDataRepository,
    private val clock: FinanceClock,
    private val completeMonthly: CompleteMonthlyOccurrencesUseCase,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(preview: ImportPreview): ImportResult {
        val parsed = preview.parsed
        if (parsed == null || preview.hasIssues) return ImportResult.Rejected(preview.issues, preview.issueTotal)
        val now = clock.now()
        val result = withContext(dispatcher) {
            series.exclusively {
                data.importData(preview.owner) { snapshot ->
                    val log = IssueLog()
                    val plan = planImport(parsed, snapshot, now, log)
                    if (log.total > 0) {
                        ImportDecision(ImportWrites(at = now), ImportResult.Rejected(log.items, log.total))
                    } else {
                        val imported = ImportResult.Imported(plan.summary, plan.summary != preview.summary)
                        ImportDecision(plan.writes, imported)
                    }
                }
            } ?: ImportResult.Rejected(listOf(ImportIssue(null, null, null, ImportIssueReason.StorageChanged)), 1)
        }
        if (result is ImportResult.Imported && result.summary.changed > 0) {
            try {
                completeMonthly()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
        return result
    }
}
