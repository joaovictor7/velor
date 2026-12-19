package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinancialAccount
import kotlinx.datetime.LocalDate

data class TransferSideBalance(val beforeCents: Long, val afterCents: Long)

/**
 * A side is null when it has no account, when both sides are the same account, when its account is not in
 * [FinanceLimits.DEFAULT_CURRENCY] or when the two currencies differ (the same cents cannot move between them).
 * [pending] is true when there is an amount but the balances only change after the transfer is paid.
 */
data class TransferBalancePreview(
    val from: TransferSideBalance?,
    val to: TransferSideBalance?,
    val pending: Boolean,
)

/**
 * Balance of each account of a transfer today and after saving it, using the [Ledger] balance rule: only a transfer
 * paid on [date] today or before ([settled] and [canSettleEntry]) moves the balances. [editingId] is the stored
 * transfer being edited: its own effect leaves the "after" balance before the new one is applied, so it never counts
 * twice, while "before" stays the real balance today. Archived accounts and negative balances are shown as they are.
 */
fun Ledger.previewTransfer(
    fromAccountId: String?,
    toAccountId: String?,
    amountMagnitudeCents: Long,
    date: LocalDate?,
    settled: Boolean,
    editingId: String? = null,
): TransferBalancePreview {
    val from = accounts.firstOrNull { it.id == fromAccountId }
    val to = accounts.firstOrNull { it.id == toAccountId }
    val conflict = from != null && to != null && (from.id == to.id || from.currency != to.currency)
    fun usable(account: FinancialAccount?) =
        account != null && !conflict && account.currency == FinanceLimits.DEFAULT_CURRENCY
    val amount = amountMagnitudeCents.coerceAtLeast(0L)
    val appliesNow = settled && date != null && canSettleEntry(date, today)
    fun side(accountId: String, sign: Long): TransferSideBalance {
        val base = if (editingId == null) balance(accountId) else balanceWithout(accountId, editingId)
        return TransferSideBalance(
            beforeCents = balance(accountId),
            afterCents = if (appliesNow) base + sign * amount else base,
        )
    }
    return TransferBalancePreview(
        from = from?.takeIf(::usable)?.let { side(it.id, sign = -1L) },
        to = to?.takeIf(::usable)?.let { side(it.id, sign = 1L) },
        pending = amount > 0L && !appliesNow,
    )
}
