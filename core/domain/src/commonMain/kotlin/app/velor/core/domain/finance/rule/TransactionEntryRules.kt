package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate

/** Accounts a new entry can use: not archived, in the order the accounts screen shows them. */
fun List<FinancialAccount>.selectableForEntry(): List<FinancialAccount> =
    filterNot { it.isArchived }.sortedBy { it.name.lowercase() }

/** The category flow a type of entry uses; null for transfers. */
fun TransactionType.entryCategoryFlow(): CategoryFlow? = when (this) {
    TransactionType.EXPENSE -> CategoryFlow.EXPENSE
    TransactionType.INCOME -> CategoryFlow.INCOME
    else -> null
}

/** The sign comes from the type: expenses and transfers leave the account, income enters it. */
fun signedEntryAmount(type: TransactionType, magnitudeCents: Long): Long =
    if (type == TransactionType.INCOME) magnitudeCents else -magnitudeCents

/** A transaction can only be marked as paid when its date is not in the future. */
fun canSettleEntry(date: LocalDate, today: LocalDate): Boolean = date <= today

/** The payment date to store: none when pending, the previous one when it was already paid, else the entry date. */
fun settledOnForEntry(settled: Boolean, date: LocalDate, previousSettledOn: LocalDate?): LocalDate? =
    if (settled) previousSettledOn ?: date else null

/** Only simple entries are edited as such: not part of a series and not a balance adjustment. */
fun FinancialTransaction.isSimpleEntry(): Boolean =
    seriesId == null && type != TransactionType.ADJUSTMENT

/** The account of the most recently created transaction, balance adjustments aside. */
fun lastUsedAccountId(transactions: List<FinancialTransaction>): String? =
    transactions.filter { it.type != TransactionType.ADJUSTMENT }.maxByOrNull { it.createdAt }?.accountId

/** The last used account while it is selectable, otherwise the first selectable one. */
fun defaultEntryAccountId(accounts: List<FinancialAccount>, lastUsedId: String?): String? {
    val selectable = accounts.selectableForEntry()
    return selectable.firstOrNull { it.id == lastUsedId }?.id ?: selectable.firstOrNull()?.id
}

/** The first selectable account other than [accountId], the default destination of a transfer. */
fun defaultCounterAccountId(accounts: List<FinancialAccount>, accountId: String?): String? =
    accounts.selectableForEntry().firstOrNull { it.id != accountId }?.id
