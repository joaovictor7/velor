package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.counterAmountError
import app.velor.core.domain.finance.rule.dateInMonth
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.occurrenceOf
import kotlin.time.Instant

internal class PlanOutcome(val summary: ImportSummary, val writes: ImportWrites)

private enum class Change { NEW, UPDATED, RESTORED, OLDER, SAME }

private class Entry<T>(val row: Int, val value: T, val change: Change, val stored: StoredRecord<T>?) {
    val written get() = change == Change.NEW || change == Change.UPDATED || change == Change.RESTORED
}

private class Versioning<T>(
    val id: (T) -> String,
    val createdAt: (T) -> Instant,
    val updatedAt: (T) -> Instant,
    val clean: (T) -> T,
    val stamp: (T, createdAt: Instant, updatedAt: Instant) -> T,
)

private fun <T> classify(
    file: ExchangeFile,
    rows: List<Parsed<T>>,
    stored: Map<String, StoredRecord<T>>,
    now: Instant,
    versioning: Versioning<T>,
    log: IssueLog,
    neverEdited: (stored: T, file: T) -> Boolean = { _, _ -> false },
    keepsEdited: (stored: T, file: T) -> Boolean = { _, _ -> false },
    blocksRestore: (T) -> Boolean = { false },
    blocksNew: (T) -> Boolean = { false },
    refines: (stored: T, file: T) -> Boolean = { _, _ -> false },
): List<Entry<T>> = rows.map { parsed ->
    val value = parsed.value
    val current = stored[versioning.id(value)]
    val kept = current?.value
    when {
        current == null || kept == null ->
            Entry(parsed.row, value, if (blocksNew(value)) Change.OLDER else Change.NEW, null)
        current.deletedAt != null && blocksRestore(value) -> Entry(parsed.row, kept, Change.OLDER, current)
        current.deletedAt != null ->
            Entry(parsed.row, versioning.stamp(value, versioning.createdAt(kept), now), Change.RESTORED, current)
        versioning.stamp(value, versioning.createdAt(kept), versioning.updatedAt(kept)) == versioning.clean(kept) ->
            Entry(parsed.row, kept, Change.SAME, current)
        neverEdited(kept, value) -> Entry(
            parsed.row,
            versioning.stamp(
                value, minOf(versioning.createdAt(kept), versioning.createdAt(value)), versioning.updatedAt(value),
            ),
            Change.UPDATED, current,
        )
        keepsEdited(kept, value) -> Entry(parsed.row, kept, Change.OLDER, current)
        versioning.updatedAt(value) > versioning.updatedAt(kept) -> Entry(
            parsed.row, versioning.stamp(value, versioning.createdAt(kept), versioning.updatedAt(value)),
            Change.UPDATED, current,
        )
        versioning.updatedAt(value) < versioning.updatedAt(kept) -> Entry(parsed.row, kept, Change.OLDER, current)
        refines(kept, value) -> Entry(
            parsed.row, versioning.stamp(value, versioning.createdAt(kept), versioning.updatedAt(value)),
            Change.UPDATED, current,
        )
        else -> {
            log.add(ImportIssue(file, parsed.row, "updated_at", ImportIssueReason.SameTimestampDifferentContent))
            Entry(parsed.row, kept, Change.OLDER, current)
        }
    }
}

private fun <T> List<Entry<T>>.counts() = ImportCounts(
    created = count { it.change == Change.NEW },
    updated = count { it.change == Change.UPDATED },
    restored = count { it.change == Change.RESTORED },
    olderIgnored = count { it.change == Change.OLDER },
    unchanged = count { it.change == Change.SAME },
)

private fun <T> List<Entry<T>>.rows() = filter { it.written }.map { ImportRow(it.value, it.change == Change.RESTORED) }

/**
 * Compares the parsed file with [snapshot] and reports in [log] everything that stops it. Nothing in the database is
 * ever deleted, except that a deletion recorded in the file reaches the monthly occurrence of the same series and
 * month generated here and never edited: rows missing from the file stay. A system category whose id differs from the
 * one stored for the same key is the stored one; a row deleted in the database that the file has comes back; of two
 * versions the later `updated_at` wins, except that a monthly occurrence never edited (`created_at` equal to
 * `updated_at`) loses to one that was edited, even a later one; equal content is left alone.
 */
internal fun planImport(parsed: ParsedImport, snapshot: FinanceSnapshot, now: Instant, log: IssueLog): PlanOutcome {
    if (snapshot.unreadRecords > 0) log.add(ImportIssue(null, null, null, ImportIssueReason.UnreadRecords))
    val alias = HashMap<String, String>()
    var mapped = 0
    val byKey = snapshot.categories.filter { it.value.systemKey != null }.groupBy { it.value.systemKey!! }
    val categoryIds = HashSet<String>()
    val storedCategories = snapshot.categories.associateBy { it.value.id }
    val fileCategories = parsed.categories.mapNotNull { row ->
        val category = row.value
        val candidates = category.systemKey?.let { byKey[it] }.orEmpty()
        val target = candidates.firstOrNull { it.value.id == category.id }
            ?: candidates.minWithOrNull(compareBy({ it.deletedAt != null }, { it.value.createdAt }, { it.value.id }))
        val remapped = if (target != null && target.value.id != category.id) {
            alias[category.id] = target.value.id
            mapped++
            Parsed(row.row, category.copy(id = target.value.id))
        } else {
            row
        }
        if (categoryIds.add(remapped.value.id)) {
            remapped
        } else {
            log.add(ImportIssue(ExchangeFile.CATEGORIES, row.row, "id", ImportIssueReason.DuplicateId))
            null
        }
    }.map { row ->
        val keptIcon = storedCategories[row.value.id]?.value?.icon
        if (row.value.icon == null && keptIcon != null) Parsed(row.row, row.value.copy(icon = keptIcon)) else row
    }
    val fileSeries = parsed.series.map { row ->
        row.value.categoryId.let { alias[it] }?.let { Parsed(row.row, row.value.copy(categoryId = it)) } ?: row
    }
    val remappedTransactions = parsed.transactions.map { row ->
        row.value.categoryId?.let { alias[it] }?.let { Parsed(row.row, row.value.copy(categoryId = it)) } ?: row
    }

    val storedAccounts = snapshot.accounts.associateBy { it.value.id }
    val fileAccounts = parsed.accounts.map { row ->
        val keptDay = storedAccounts[row.value.id]?.value?.statementClosingDay
        if (row.value.statementClosingDay == null && keptDay != null && row.value.settleInstallmentsFrom != null) {
            Parsed(row.row, row.value.copy(statementClosingDay = keptDay))
        } else {
            row
        }
    }
    val accounts = classify(
        ExchangeFile.ACCOUNTS, fileAccounts, storedAccounts, now,
        Versioning({ it.id }, { it.createdAt }, { it.updatedAt }, { it.cleaned() }) { v, created, updated ->
            v.copy(createdAt = created, updatedAt = updated)
        },
        log,
    )
    val categories = classify(
        ExchangeFile.CATEGORIES, fileCategories, snapshot.categories.associateBy { it.value.id }, now,
        Versioning({ it.id }, { it.createdAt }, { it.updatedAt }, { it.cleaned() }) { v, created, updated ->
            v.copy(createdAt = created, updatedAt = updated)
        },
        log,
        neverEdited = { kept, _ -> kept.systemKey != null && kept.createdAt == kept.updatedAt },
        refines = { kept, file ->
            kept.icon == null && file.icon != null &&
                file.copy(icon = null, createdAt = kept.createdAt, updatedAt = kept.updatedAt).cleaned() ==
                kept.cleaned()
        },
    )
    val finalFlows = HashMap<String, CategoryFlow>()
    snapshot.categories.forEach { finalFlows[it.value.id] = it.value.flow }
    categories.filter { it.written }.forEach { finalFlows[it.value.id] = it.value.flow }
    fun otherIdOf(flow: CategoryFlow): String? {
        val key = DefaultCategory.otherFor(flow).key
        return byKey[key]?.minWithOrNull(compareBy({ it.deletedAt != null }, { it.value.createdAt }, { it.value.id }))
            ?.value?.id ?: fileCategories.firstOrNull { it.value.systemKey == key }?.value?.id
    }
    val movedSeries = HashSet<Int>()
    val seriesToCompare = fileSeries.map { row ->
        val expected = row.value.categoryFlow
        val flow = finalFlows[row.value.categoryId]
        val other = if (flow != null && flow != expected) otherIdOf(expected) else null
        if (other != null) {
            movedSeries.add(row.row)
            Parsed(row.row, row.value.copy(categoryId = other))
        } else {
            row
        }
    }
    val series = classify(
        ExchangeFile.SERIES, seriesToCompare, snapshot.series.associateBy { it.value.id }, now,
        Versioning({ it.id }, { it.createdAt }, { it.updatedAt }, { it.cleaned() }) { v, created, updated ->
            v.copy(createdAt = created, updatedAt = updated)
        },
        log,
    )
    val finalSeries = HashMap<String, TransactionSeries>()
    snapshot.series.filter { it.deletedAt == null }.forEach { finalSeries[it.value.id] = it.value }
    series.filter { it.written }.forEach { finalSeries[it.value.id] = it.value }
    val keptSeries = finalSeries - series.filter { it.written }.map { it.value.id }.toSet()
    val withoutCategory = HashSet<Int>()
    val storedTransactions = snapshot.transactions.associateBy { it.value.id }
    val fileTransactions = remappedTransactions.map { row ->
        val flow = row.value.categoryId?.let { finalFlows[it] }
        if (flow != null && flow != row.value.type.entryCategoryFlow()) {
            withoutCategory.add(row.row)
            Parsed(row.row, row.value.copy(categoryId = null))
        } else {
            row
        }
    }.map { row ->
        val kept = storedTransactions[row.value.id]?.value
        val keptAmount = kept?.counterAmountCents
        val sameAccounts = kept != null && kept.accountId == row.value.accountId &&
            kept.counterAccountId == row.value.counterAccountId
        val withAmount = if (row.value.counterAmountCents == null && keptAmount != null && sameAccounts) {
            Parsed(row.row, row.value.copy(counterAmountCents = keptAmount))
        } else {
            row
        }
        val keepsMark = row.row in parsed.undeclaredNextStatement && kept != null && kept.onNextStatement &&
            kept.accountId == row.value.accountId
        if (keepsMark) Parsed(withAmount.row, withAmount.value.copy(onNextStatement = true)) else withAmount
    }
    val transactions = classify(
        ExchangeFile.TRANSACTIONS, fileTransactions, snapshot.transactions.associateBy { it.value.id }, now,
        Versioning({ it.id }, { it.createdAt }, { it.updatedAt }, { it.cleaned() }) { v, created, updated ->
            v.copy(createdAt = created, updatedAt = updated)
        },
        log,
        neverEdited = { kept, file -> kept.isGeneratedOccurrence() && file.wasEdited() },
        keepsEdited = { kept, file -> file.isGeneratedOccurrence() && kept.wasEdited() },
        blocksRestore = { endedBefore(it, finalSeries) },
        blocksNew = { endedBefore(it, keptSeries) },
        refines = { kept, file ->
            kept.categoryId == null && file.categoryId != null &&
                file.copy(categoryId = null, createdAt = kept.createdAt, updatedAt = kept.updatedAt).cleaned() ==
                kept.cleaned()
        },
    )
    val deletedOccurrences = planDeletedOccurrences(parsed.tombstones, snapshot, finalSeries, transactions, now, log)

    val repeatedSiglas = checkCoherence(parsed, snapshot, accounts, categories, series, transactions, log)

    val summary = ImportSummary(
        accounts.counts(), categories.counts(), series.counts(), transactions.counts(), mapped, repeatedSiglas,
        deletedOccurrences.size, transactions.count { it.written && it.row in withoutCategory },
        series.count { it.written && it.row in movedSeries },
    )
    val writes = ImportWrites(
        accounts.rows(), categories.rows(), series.rows(), transactions.rows() + deletedOccurrences, now,
    )
    return PlanOutcome(summary, writes)
}

private fun FinancialTransaction.wasEdited() = updatedAt > createdAt

// The generator stamps a new occurrence with the current time, which must not beat a real edit made elsewhere.
private fun FinancialTransaction.isGeneratedOccurrence() =
    seriesId != null && occurrenceMonth != null && createdAt == updatedAt

// Ending the series is a later decision than the backup: its later occurrences stay deleted (the only place).
private fun endedBefore(transaction: FinancialTransaction, series: Map<String, TransactionSeries>): Boolean {
    val owner = transaction.seriesId?.let { series[it] } ?: return false
    val end = owner.endDate ?: return false
    val month = transaction.occurrenceMonth ?: return false
    return owner.kind.isRecurring && !transaction.settled && dateInMonth(month, owner.dayOfMonth) > end
}

private fun slotOf(transaction: FinancialTransaction): String? {
    val owner = transaction.seriesId ?: return null
    return transaction.occurrenceMonth?.let { "$owner|$it" }
}

private fun planDeletedOccurrences(
    tombstones: List<Parsed<Tombstone>>,
    snapshot: FinanceSnapshot,
    finalSeries: Map<String, TransactionSeries>,
    transactions: List<Entry<FinancialTransaction>>,
    now: Instant,
    log: IssueLog,
): List<ImportRow<FinancialTransaction>> {
    val taken = HashSet<String>()
    val slots = HashSet<String>()
    (snapshot.transactions.map { it.value } + transactions.map { it.value }).forEach { row ->
        taken += row.id
        slotOf(row)?.let { slots += it }
    }
    val writtenIds = transactions.filter { it.written }.map { it.value.id }.toSet()
    val untouched = HashMap<String, FinancialTransaction>()
    snapshot.transactions.forEach { stored ->
        val row = stored.value
        val slot = slotOf(row)
        if (slot != null && stored.deletedAt == null && row.isGeneratedOccurrence() && row.id !in writtenIds) {
            untouched[slot] = row
        }
    }
    return tombstones.mapNotNull { row ->
        val tombstone = row.value
        val owner = finalSeries[tombstone.seriesId]
        val reason = when {
            owner == null -> ImportIssueReason.UnknownSeries
            !owner.kind.isRecurring -> ImportIssueReason.SeriesLinkMismatch
            else -> null
        }
        if (reason != null) {
            log.add(ImportIssue(ExchangeFile.TRANSACTIONS, row.row, "series_id", reason))
            return@mapNotNull null
        }
        val key = "${tombstone.seriesId}|${tombstone.month}"
        val generated = untouched.remove(key)
        if (generated != null) {
            return@mapNotNull ImportRow(generated, restore = false, deletedAt = tombstone.deletedAt)
        }
        val placeholder = owner?.occurrenceOf(tombstone.month, tombstone.id, now)
        if (placeholder == null || tombstone.id in taken || key in slots) {
            null
        } else {
            taken += tombstone.id
            slots += key
            ImportRow(placeholder, restore = false, deletedAt = tombstone.deletedAt)
        }
    }
}

private fun checkCoherence(
    parsed: ParsedImport,
    snapshot: FinanceSnapshot,
    accounts: List<Entry<FinancialAccount>>,
    categories: List<Entry<Category>>,
    series: List<Entry<TransactionSeries>>,
    transactions: List<Entry<FinancialTransaction>>,
    log: IssueLog,
): Int {
    val finalAccounts = HashMap<String, FinancialAccount>()
    snapshot.accounts.filter { it.deletedAt == null }.forEach { finalAccounts[it.value.id] = it.value }
    accounts.filter { it.written }.forEach { finalAccounts[it.value.id] = it.value }
    val finalFlows = HashMap<String, CategoryFlow>()
    snapshot.categories.forEach { finalFlows[it.value.id] = it.value.flow }
    categories.filter { it.written }.forEach { finalFlows[it.value.id] = it.value.flow }
    val finalSeries = HashMap<String, TransactionSeries>()
    snapshot.series.filter { it.deletedAt == null }.forEach { finalSeries[it.value.id] = it.value }
    series.filter { it.written }.forEach { finalSeries[it.value.id] = it.value }

    val badAccounts = parsed.invalidIds[ExchangeFile.ACCOUNTS].orEmpty()
    val badSeries = parsed.invalidIds[ExchangeFile.SERIES].orEmpty()
    fun issue(file: ExchangeFile, row: Int, column: String, reason: ImportIssueReason) =
        log.add(ImportIssue(file, row, column, reason))
    fun accountKnown(id: String) = id in finalAccounts || id in badAccounts

    fun hasRecords(accountId: String) =
        snapshot.transactions.any { it.value.accountId == accountId || it.value.counterAccountId == accountId } ||
            snapshot.series.any { it.value.accountId == accountId }
    for (entry in accounts.filter { it.written }) {
        val stored = entry.stored?.value
        val currency = entry.value.currency
        if (stored == null || currency != stored.currency) {
            when {
                !SupportedCurrencies.isSupported(currency) ->
                    issue(ExchangeFile.ACCOUNTS, entry.row, "currency", ImportIssueReason.UnsupportedCurrency)
                stored != null && hasRecords(stored.id) ->
                    issue(ExchangeFile.ACCOUNTS, entry.row, "currency", ImportIssueReason.CurrencyLocked)
            }
        }
    }

    for (entry in series.filter { it.written }) {
        val s = entry.value
        if (!accountKnown(s.accountId)) {
            issue(ExchangeFile.SERIES, entry.row, "account_id", ImportIssueReason.UnknownAccount)
        }
        finalAccounts[s.accountId]?.let {
            if (it.currency != s.currency) {
                issue(ExchangeFile.SERIES, entry.row, "currency", ImportIssueReason.CurrencyMismatch)
            }
        }
        val flow = finalFlows[s.categoryId]
        val expected = s.categoryFlow
        if (flow != null && flow != expected) {
            issue(ExchangeFile.SERIES, entry.row, "category_id", ImportIssueReason.CategoryFlowMismatch)
        }
    }

    for (entry in transactions.filter { it.written }) {
        val t = entry.value
        if (!accountKnown(t.accountId)) {
            issue(ExchangeFile.TRANSACTIONS, entry.row, "account_id", ImportIssueReason.UnknownAccount)
        }
        t.counterAccountId?.let {
            if (!accountKnown(it)) {
                issue(ExchangeFile.TRANSACTIONS, entry.row, "counter_account_id", ImportIssueReason.UnknownAccount)
            }
        }
        val origin = finalAccounts[t.accountId]
        if (origin != null && origin.currency != t.currency) {
            issue(ExchangeFile.TRANSACTIONS, entry.row, "currency", ImportIssueReason.CurrencyMismatch)
        }
        val destination = t.counterAccountId?.let { finalAccounts[it] }
        if (t.type == TransactionType.TRANSFER && origin != null && destination != null) {
            val reason = when (t.counterAmountError(origin, destination)) {
                FinanceError.MissingCounterAmount -> ImportIssueReason.MissingCounterAmount
                FinanceError.UnexpectedCounterAmount -> ImportIssueReason.UnexpectedCounterAmount
                FinanceError.InvalidCounterAmount -> ImportIssueReason.InvalidCounterAmount
                else -> null
            }
            if (reason != null) issue(ExchangeFile.TRANSACTIONS, entry.row, "counter_amount_cents", reason)
        }
        val seriesId = t.seriesId
        if (seriesId != null && seriesId !in badSeries) {
            val owner = finalSeries[seriesId]
            when {
                owner == null ->
                    issue(ExchangeFile.TRANSACTIONS, entry.row, "series_id", ImportIssueReason.UnknownSeries)
                owner.kind == SeriesKind.INSTALLMENT &&
                    (t.installmentNumber == null || t.installmentNumber > (owner.installments ?: 0)) ->
                    issue(
                        ExchangeFile.TRANSACTIONS, entry.row, "installment_number",
                        ImportIssueReason.SeriesLinkMismatch,
                    )
                owner.kind.isRecurring && t.occurrenceMonth == null ->
                    issue(
                        ExchangeFile.TRANSACTIONS, entry.row, "occurrence_month",
                        ImportIssueReason.SeriesLinkMismatch,
                    )
            }
        }
    }

    val finalTransactions = LinkedHashMap<String, FinancialTransaction>()
    snapshot.transactions.forEach { finalTransactions[it.value.id] = it.value }
    val written = transactions.filter { it.written }
    written.forEach { finalTransactions[it.value.id] = it.value }
    val writtenIds = written.map { it.value.id }.toSet()
    val claimed = HashMap<String, String>()
    fun slots(t: FinancialTransaction): List<Pair<String, String>> = buildList {
        val owner = t.seriesId ?: return@buildList
        t.installmentNumber?.let { add("$owner|I|$it" to "installment_number") }
        t.occurrenceMonth?.let { add("$owner|M|$it" to "occurrence_month") }
    }
    finalTransactions.values.filter { it.id !in writtenIds }.forEach { t ->
        slots(t).forEach { claimed[it.first] = t.id }
    }
    for (entry in written) {
        for ((key, column) in slots(entry.value)) {
            val holder = claimed[key]
            if (holder != null && holder != entry.value.id) {
                val reason = if (column == "installment_number") {
                    ImportIssueReason.DuplicateInstallment
                } else {
                    ImportIssueReason.DuplicateOccurrenceMonth
                }
                issue(ExchangeFile.TRANSACTIONS, entry.row, column, reason)
            } else {
                claimed[key] = entry.value.id
            }
        }
    }

    val overriddenTransactions = transactions.map { it.value.id }.toSet()
    val overriddenSeries = series.map { it.value.id }.toSet()
    val localLiveTransactions = snapshot.transactions.filter {
        it.deletedAt == null && it.value.id !in overriddenTransactions
    }
    val localLiveSeries = snapshot.series.filter { it.deletedAt == null && it.value.id !in overriddenSeries }
    for (entry in categories.filter { it.written }) {
        val category = entry.value
        val changedFlow = entry.stored != null && entry.stored.value.flow != category.flow
        if (changedFlow) {
            val inUse = localLiveTransactions.any {
                it.value.categoryId == category.id &&
                    it.value.type.entryCategoryFlow()?.let { f -> f != category.flow } == true
            } || localLiveSeries.any {
                it.value.categoryId == category.id &&
                    it.value.categoryFlow != category.flow
            }
            if (inUse) issue(ExchangeFile.CATEGORIES, entry.row, "flow", ImportIssueReason.CategoryFlowInUse)
        }
    }
    return repeatedSiglas(snapshot, accounts)
}

private fun repeatedSiglas(
    snapshot: FinanceSnapshot,
    accounts: List<Entry<FinancialAccount>>,
): Int {
    val writtenAccounts = accounts.filter { it.written && !it.value.isArchived }.map { it.value }
    val writtenAccountIds = accounts.filter { it.written }.map { it.value.id }.toSet()
    val finalAccounts = snapshot.accounts
        .filter { it.deletedAt == null && !it.value.isArchived && it.value.id !in writtenAccountIds }
        .map { it.value } + writtenAccounts
    val repeatedAccounts = writtenAccounts.count { written -> finalAccounts.count { it.sigla == written.sigla } > 1 }
    return repeatedAccounts
}
