package app.velor.core.designsystem.component.ledger

import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.EntryOutcome
import app.velor.core.domain.finance.rule.EntryState
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.domain.finance.rule.displayIcon
import app.velor.core.domain.finance.rule.isSimpleEntry
import app.velor.core.domain.finance.rule.outcomeOf
import app.velor.core.domain.finance.rule.resolveCategory
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

enum class LedgerEntryKind { Expense, Income, Transfer, Adjustment }

enum class LedgerEntryStatus { Settled, Pending, AwaitingStatement, Overdue, OnInvoice, NextInvoice, NextInvoicePaid }

/**
 * A transaction as the lists and the detail show it; [amountCents] follows the point of view it was built for.
 * [statementMonth] (1 to 12) is the month where a [LedgerEntryStatus.NextInvoice] or
 * [LedgerEntryStatus.NextInvoicePaid] entry counts. [unsent] is true while the latest change to the entry is still to
 * be sent to the account.
 */
data class LedgerEntry(
    val id: String,
    val kind: LedgerEntryKind,
    val sigla: String,
    val description: String,
    val categoryName: String?,
    val accountName: String,
    val counterAccountName: String?,
    val amountCents: Long,
    val signed: Boolean,
    val date: LocalDate,
    val status: LedgerEntryStatus,
    val installmentNumber: Int?,
    val installmentCount: Int?,
    val monthly: Boolean,
    val outOfCalc: Boolean,
    val canPay: Boolean,
    val simple: Boolean,
    val showAccount: Boolean,
    val seriesId: String? = null,
    val icon: CategoryIcon? = null,
    val accountSigla: String = "",
    val accountLogoUrl: String? = null,
    val counterAccountSigla: String = "",
    val counterAccountLogoUrl: String? = null,
    val dueToday: Boolean = false,
    val accountLogoShared: Boolean = false,
    val counterAccountLogoShared: Boolean = false,
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val statementMonth: Int? = null,
    val unsent: Boolean = false,
    val yearly: Boolean = false,
)

/**
 * Turns the transactions of [ledger] into [LedgerEntry]; [series] gives the installment count of each one. Without a
 * [perspectiveAccountId] a transfer is neutral and unsigned; with one it shows its effect on
 * that account, in the currency and with the amount of that account; any other entry is in the currency of its own
 * account. [logoOf] gives the logo link of an account, or null to show only its name. An account whose logo
 * another active account of the ledger also has is flagged ([LedgerEntry.accountLogoShared]) so the logo is never the
 * only way to tell them apart.
 *
 * [shownMonth] is the month the list counts its entries in (today's month by default; the statement passes the open
 * month). An entry on the next statement that does not count yet in [shownMonth] is [LedgerEntryStatus.NextInvoice]
 * or [LedgerEntryStatus.NextInvoicePaid] (also once the statement settles it), even when its statement month is
 * already over; from its statement month on it is like any other, and overdue by [isOverdue]. A marked installment is
 * never due today. Anything
 * pending but a balance adjustment can be paid ([EntryOutcome.canPay]). The rules are in [outcomeOf]; this only
 * translates.
 */
class LedgerEntryFactory(
    private val ledger: Ledger,
    private val categories: List<Category>,
    series: List<TransactionSeries>,
    private val logoOf: (FinancialAccount) -> String? = { null },
    private val shownMonth: YearMonth = ledger.today.yearMonth,
) {
    private val installmentCounts = series.mapNotNull { s -> s.installments?.let { s.id to it } }.toMap()
    private val yearlySeries = series.filter { it.kind == SeriesKind.YEARLY }.map { it.id }.toSet()
    private val accountsById = ledger.accounts.associateBy { it.id }
    private val logos = ledger.accounts.associate { it.id to logoOf(it) }
    private val sharedLogos = sharedLogoAccountIds(ledger.accounts, logos)

    fun create(transaction: FinancialTransaction, perspectiveAccountId: String? = null): LedgerEntry {
        val account = accountsById[transaction.accountId]
        val counter = transaction.counterAccountId?.let(accountsById::get)
        val category = resolveCategory(transaction, categories)
        val shownAccount = if (counter != null && counter.id == perspectiveAccountId) counter else account
        val kind = when (transaction.type) {
            TransactionType.EXPENSE -> LedgerEntryKind.Expense
            TransactionType.INCOME -> LedgerEntryKind.Income
            TransactionType.TRANSFER -> LedgerEntryKind.Transfer
            TransactionType.ADJUSTMENT -> LedgerEntryKind.Adjustment
        }
        val outcome = ledger.outcomeOf(transaction, shownMonth)
        val status = when (outcome.state) {
            EntryState.PAID -> if (outcome.countsLater) LedgerEntryStatus.NextInvoicePaid else LedgerEntryStatus.Settled
            EntryState.ON_STATEMENT ->
                if (outcome.countsLater) LedgerEntryStatus.NextInvoicePaid else LedgerEntryStatus.OnInvoice
            EntryState.PENDING -> when {
                outcome.countsLater -> LedgerEntryStatus.NextInvoice
                outcome.awaitedStatementDate != null -> LedgerEntryStatus.AwaitingStatement
                else -> LedgerEntryStatus.Pending
            }
            EntryState.OVERDUE -> LedgerEntryStatus.Overdue
        }
        val seriesId = transaction.seriesId
        return LedgerEntry(
            id = transaction.id,
            kind = kind,
            sigla = category?.sigla ?: account?.sigla.orEmpty(),
            description = transaction.description,
            categoryName = category?.name,
            accountName = account?.name.orEmpty(),
            counterAccountName = counter?.name,
            amountCents = displayAmount(transaction, perspectiveAccountId),
            signed = kind != LedgerEntryKind.Transfer || perspectiveAccountId != null,
            date = transaction.date,
            status = status,
            installmentNumber = transaction.installmentNumber,
            installmentCount = seriesId?.let(installmentCounts::get),
            monthly = seriesId != null && transaction.installmentNumber == null,
            yearly = seriesId in yearlySeries,
            outOfCalc = transaction.excludedFromTotals,
            canPay = outcome.canPay,
            simple = transaction.isSimpleEntry(),
            showAccount = perspectiveAccountId == null,
            seriesId = seriesId,
            icon = category?.displayIcon,
            accountSigla = account?.sigla.orEmpty(),
            accountLogoUrl = account?.let { logos[it.id] },
            counterAccountSigla = counter?.sigla.orEmpty(),
            counterAccountLogoUrl = counter?.let { logos[it.id] },
            dueToday = outcome.dueToday,
            accountLogoShared = account?.id in sharedLogos,
            counterAccountLogoShared = counter?.id in sharedLogos,
            currencyCode = shownAccount?.currency ?: ledger.principalCurrency,
            unsent = ledger.isUnsent(transaction),
            statementMonth = (transaction.countingMonth.month.ordinal + 1).takeIf {
                status == LedgerEntryStatus.NextInvoice || status == LedgerEntryStatus.NextInvoicePaid
            },
        )
    }

    private fun displayAmount(transaction: FinancialTransaction, perspectiveAccountId: String?): Long = when {
        transaction.type != TransactionType.TRANSFER -> transaction.amountCents
        perspectiveAccountId == null -> -transaction.amountCents
        perspectiveAccountId == transaction.counterAccountId -> transaction.counterEffectCents
        else -> transaction.amountCents
    }
}

internal fun sharedLogoAccountIds(accounts: List<FinancialAccount>, logos: Map<String, String?>): Set<String> {
    val activeByLogo = accounts.filterNot { it.isArchived }.mapNotNull { logos[it.id] }.groupingBy { it }.eachCount()
    return accounts.filter { account ->
        val logo = logos[account.id] ?: return@filter false
        val others = (activeByLogo[logo] ?: 0) - if (account.isArchived) 0 else 1
        others > 0
    }.map { it.id }.toSet()
}
