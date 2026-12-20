package app.velor.core.domain.finance.rule

import kotlinx.datetime.LocalDate

data class TransferSideBalance(val beforeCents: Long, val afterCents: Long)

/**
 * A side is null when it has no account, when both sides are the same account or, for the destination of a transfer
 * between currencies, when there is no destination amount. [pending] is true when there is an amount but the balances
 * only change after the transfer is paid.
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
 * twice, while "before" stays the real balance today. Each side is in the currency of its account: between different
 * currencies the origin loses [amountMagnitudeCents] and the destination gains [counterAmountMagnitudeCents]. Archived
 * accounts and negative balances are shown as they are.
 */
fun Ledger.previewTransfer(
    fromAccountId: String?,
    toAccountId: String?,
    amountMagnitudeCents: Long,
    date: LocalDate?,
    settled: Boolean,
    editingId: String? = null,
    counterAmountMagnitudeCents: Long? = null,
): TransferBalancePreview {
    val from = accounts.firstOrNull { it.id == fromAccountId }
    val to = accounts.firstOrNull { it.id == toAccountId }
    val conflict = from != null && to != null && from.id == to.id
    val crossCurrency = from != null && to != null && from.currency != to.currency
    val amount = amountMagnitudeCents.coerceAtLeast(0L)
    val counterAmount = if (crossCurrency) counterAmountMagnitudeCents?.takeIf { it > 0L } else amount
    val appliesNow = settled && date != null && canSettleEntry(date, today)
    fun side(accountId: String, sign: Long, delta: Long): TransferSideBalance {
        val base = if (editingId == null) balance(accountId) else balanceWithout(accountId, editingId)
        return TransferSideBalance(
            beforeCents = balance(accountId),
            afterCents = if (appliesNow) base + sign * delta else base,
        )
    }
    return TransferBalancePreview(
        from = from?.takeIf { !conflict }?.let { side(it.id, sign = -1L, delta = amount) },
        to = if (to == null || conflict || counterAmount == null) {
            null
        } else {
            side(to.id, sign = 1L, delta = counterAmount)
        },
        pending = amount > 0L && !appliesNow,
    )
}
