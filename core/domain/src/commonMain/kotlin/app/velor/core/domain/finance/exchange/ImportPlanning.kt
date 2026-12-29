package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.mergeTagIds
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

internal fun planImport(parsed: ParsedImport, snapshot: FinanceSnapshot, now: Instant, log: IssueLog): PlanOutcome {
    val alias = HashMap<String, String>()
    var mapped = 0
    val byKey = snapshot.categories.filter { it.value.systemKey != null }.groupBy { it.value.systemKey!! }
    val categoryIds = HashSet<String>()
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
    }
    val liveTags = snapshot.tags.filter { it.deletedAt == null }.mapTo(HashSet()) { it.value.id }
    parsed.tags.mapTo(liveTags) { it.value.id }
    val storedSeriesTags = snapshot.series.associate { it.value.id to it.value.tagIds }
    val fileSeries = parsed.series.map { row ->
        val value = row.value
        val tagIds = keepHiddenTags(value.tagIds, storedSeriesTags[value.id], liveTags)
        Parsed(row.row, value.copy(categoryId = alias[value.categoryId] ?: value.categoryId, tagIds = tagIds))
    }
    val storedTransactionTags = snapshot.transactions.associate { it.value.id to it.value.tagIds }
    val remappedTransactions = parsed.transactions.map { row ->
        val value = row.value
        val taggable = value.type.entryCategoryFlow() != null
        val stored = storedTransactionTags[value.id].takeIf { taggable }
        val tagIds = keepHiddenTags(value.tagIds, stored, liveTags)
        Parsed(row.row, value.copy(categoryId = value.categoryId?.let { alias[it] ?: it }, tagIds = tagIds))
    }

    val storedAccounts = snapshot.accounts.associateBy { it.value.id }
    val accounts = classify(
        ExchangeFile.ACCOUNTS, parsed.accounts, storedAccounts, now,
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
    val tags = classify(
        ExchangeFile.TAGS, parsed.tags, snapshot.tags.associateBy { it.value.id }, now,
        Versioning({ it.id }, { it.createdAt }, { it.updatedAt }, { it.cleaned() }) { v, created, updated ->
            v.copy(createdAt = created, updatedAt = updated)
        },
        log,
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
    val fileTransactions = remappedTransactions.map { row ->
        val flow = row.value.categoryId?.let { finalFlows[it] }
        if (flow != null && flow != row.value.type.entryCategoryFlow()) {
            withoutCategory.add(row.row)
            Parsed(row.row, row.value.copy(categoryId = null))
        } else {
            row
        }
    }
    val classified = classify(
        ExchangeFile.TRANSACTIONS, fileTransactions, snapshot.transactions.associateBy { it.value.id }, now,
        Versioning({ it.id }, { it.createdAt }, { it.updatedAt }, { it.cleaned() }) { v, created, updated ->
            v.copy(createdAt = created, updatedAt = updated)
        },
        log,
        neverEdited = { kept, file -> kept.isNeverEditedOccurrence && file.wasEdited() },
        keepsEdited = { kept, file -> file.isNeverEditedOccurrence && kept.wasEdited() },
        blocksRestore = { endedBefore(it, finalSeries) },
        blocksNew = { endedBefore(it, keptSeries) },
        refines = { kept, file ->
            kept.categoryId == null && file.categoryId != null &&
                file.copy(categoryId = null, createdAt = kept.createdAt, updatedAt = kept.updatedAt).cleaned() ==
                kept.cleaned()
        },
    )
    val transactions = yieldTakenMonths(snapshot, classified, fileTransactions.map { it.value })
    val replaced = replacedOccurrences(snapshot, transactions)
    val replacedIds = replaced.mapTo(HashSet()) { it.id }
    val deletedOccurrences =
        planDeletedOccurrences(parsed.tombstones, snapshot, finalSeries, transactions, replacedIds, now, log)

    val repeatedSiglas =
        checkCoherence(parsed, snapshot, accounts, categories, tags, series, transactions, replacedIds, log)

    val summary = ImportSummary(
        accounts.counts(), categories.counts(), tags.counts(), series.counts(), transactions.counts(), mapped,
        repeatedSiglas,
        deletedOccurrences.size, transactions.count { it.written && it.row in withoutCategory },
        series.count { it.written && it.row in movedSeries },
    )
    val replacedRows = replaced.map { ImportRow(it, restore = false, deletedAt = now) }
    val writes = ImportWrites(
        accounts.rows(), categories.rows(), series.rows(), transactions.rows() + deletedOccurrences + replacedRows, now,
        tags.rows(),
    )
    return PlanOutcome(summary, writes)
}

private fun keepHiddenTags(file: List<String>, stored: List<String>?, live: Set<String>): List<String> {
    if (stored == null) return file
    val merged = mergeTagIds(file, stored, stored.filterNotTo(HashSet()) { it in live })
    return if (merged.size == stored.size && merged.toSet() == stored.toSet()) stored else merged
}

private fun FinancialTransaction.wasEdited() = updatedAt > createdAt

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

private fun yieldTakenMonths(
    snapshot: FinanceSnapshot,
    transactions: List<Entry<FinancialTransaction>>,
    fileRows: List<FinancialTransaction>,
): List<Entry<FinancialTransaction>> {
    val writtenIds = transactions.filter { it.written }.mapTo(HashSet()) { it.value.id }
    val holders = snapshot.transactions
        .filter { it.deletedAt == null && it.value.id !in writtenIds }
        .map { it.value }
        .filter { it.settled || it.wasEdited() }
        .groupBy { slotOf(it) }
    val rowsPerSlot = fileRows.groupingBy { slotOf(it) }.eachCount()
    return transactions.map { entry ->
        val slot = slotOf(entry.value)
        val taken = entry.written && slot != null && rowsPerSlot[slot] == 1 && holders[slot].orEmpty().any {
            it.id != entry.value.id && !(it.isNeverEditedOccurrence && entry.value.wasEdited())
        }
        if (taken) Entry(entry.row, entry.stored?.value ?: entry.value, Change.OLDER, entry.stored) else entry
    }
}

// Converting an entry into a repeat keeps its id, so a database that got the series without it generates that month.
private fun replacedOccurrences(
    snapshot: FinanceSnapshot,
    transactions: List<Entry<FinancialTransaction>>,
): List<FinancialTransaction> {
    val incoming = transactions.filter { it.written && it.value.wasEdited() }
        .mapNotNullTo(HashSet()) { slotOf(it.value) }
    val inFile = transactions.mapTo(HashSet()) { it.value.id }
    return snapshot.transactions
        .filter { it.deletedAt == null && it.value.isNeverEditedOccurrence && it.value.id !in inFile }
        .map { it.value }
        .filter { slotOf(it) in incoming }
}

private fun planDeletedOccurrences(
    tombstones: List<Parsed<Tombstone>>,
    snapshot: FinanceSnapshot,
    finalSeries: Map<String, TransactionSeries>,
    transactions: List<Entry<FinancialTransaction>>,
    replacedIds: Set<String>,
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
        if (slot != null && stored.deletedAt == null && row.isNeverEditedOccurrence && row.id !in writtenIds &&
            row.id !in replacedIds
        ) {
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
    tags: List<Entry<Tag>>,
    series: List<Entry<TransactionSeries>>,
    transactions: List<Entry<FinancialTransaction>>,
    replacedIds: Set<String>,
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
    val knownTags = snapshot.tags.mapTo(HashSet()) { it.value.id }
    tags.filter { it.written }.mapTo(knownTags) { it.value.id }
    knownTags += parsed.invalidIds[ExchangeFile.TAGS].orEmpty()
    fun checkTags(file: ExchangeFile, row: Int, tagIds: List<String>, stored: List<String>?) {
        if (tagIds.any { it !in knownTags && it !in stored.orEmpty() }) {
            issue(file, row, "tag_ids", ImportIssueReason.UnknownTag)
        }
    }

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
        checkTags(ExchangeFile.SERIES, entry.row, s.tagIds, entry.stored?.value?.tagIds)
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
        checkTags(ExchangeFile.TRANSACTIONS, entry.row, t.tagIds, entry.stored?.value?.tagIds)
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

    val written = transactions.filter { it.written }
    val writtenIds = written.map { it.value.id }.toSet()
    val claimed = HashMap<String, String>()
    fun slots(t: FinancialTransaction): List<Pair<String, String>> = buildList {
        val owner = t.seriesId ?: return@buildList
        t.installmentNumber?.let { add("$owner|I|$it" to "installment_number") }
        t.occurrenceMonth?.let { add("$owner|M|$it" to "occurrence_month") }
    }
    snapshot.transactions
        .filter { it.deletedAt == null && it.value.id !in writtenIds && it.value.id !in replacedIds }
        .forEach { stored -> slots(stored.value).forEach { claimed[it.first] = stored.value.id } }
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
