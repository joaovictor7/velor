package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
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

/**
 * Whether an entry dated [date] can be marked as paid: its date must not be in the future, except for an [installment]
 * of a purchase, which can be paid ahead (see [settledOnForEntry]). Without [installment]
 * this also tells whether the date has been reached.
 */
fun canSettleEntry(date: LocalDate, today: LocalDate, installment: Boolean = false): Boolean =
    installment || date <= today

/**
 * The payment date to store: none when pending. A new paid entry is paid on its own date. An entry that was pending
 * is paid [today]. One already paid keeps its payment date, which follows the entry date only when both were equal.
 * Never later than [today], except for an installment already paid on its own date (how the lists and the detail pay
 * one), whose payment date follows its date even into the future.
 */
fun settledOnForEntry(settled: Boolean, date: LocalDate, today: LocalDate, stored: FinancialTransaction?): LocalDate? =
    when {
        !settled -> null
        stored == null -> minOf(date, today)
        stored.settledOn == null -> today
        stored.settledOn == stored.date -> if (stored.isInstallment) date else minOf(date, today)
        else -> stored.settledOn
    }

/** Only simple entries are edited as such: not part of a series and not a balance adjustment. */
fun FinancialTransaction.isSimpleEntry(): Boolean =
    seriesId == null && type != TransactionType.ADJUSTMENT

/** The last used account while it is selectable, otherwise the first selectable one. */
fun defaultEntryAccountId(accounts: List<FinancialAccount>, lastUsedId: String?): String? {
    val selectable = accounts.selectableForEntry()
    return selectable.firstOrNull { it.id == lastUsedId }?.id ?: selectable.firstOrNull()?.id
}

/** The default destination of a transfer: the only selectable account other than [accountId], else none. */
fun defaultCounterAccountId(accounts: List<FinancialAccount>, accountId: String?): String? =
    onlyOtherAccountId(accounts.selectableForEntry().map { it.id }, accountId)

/** The only id of [selectableIds] other than [accountId], else none. */
fun onlyOtherAccountId(selectableIds: List<String>, accountId: String?): String? =
    selectableIds.filter { it != accountId }.singleOrNull()

/**
 * The error of the destination amount of a transfer between [account] and [counterAccount]: required and above zero
 * when their currencies differ, absent when they are the same, and never present outside a transfer.
 */
fun FinancialTransaction.counterAmountError(
    account: FinancialAccount,
    counterAccount: FinancialAccount?,
): FinanceError? {
    val amount = counterAmountCents
    return when {
        type != TransactionType.TRANSFER || counterAccount == null ->
            if (amount != null) FinanceError.UnexpectedCounterAmount else null
        account.currency == counterAccount.currency ->
            if (amount != null) FinanceError.UnexpectedCounterAmount else null
        amount == null -> FinanceError.MissingCounterAmount
        amount <= 0L -> FinanceError.InvalidCounterAmount
        else -> null
    }
}
