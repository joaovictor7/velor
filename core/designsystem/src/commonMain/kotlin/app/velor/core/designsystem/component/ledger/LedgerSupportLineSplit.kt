package app.velor.core.designsystem.component.ledger

internal class SupportLineSlot(val natural: Int, val min: Int)

internal class SupportLineSplit(val compactRepetition: Boolean, val accounts: List<Int>, val category: Int)

/**
 * Shares [available] width on the support line when it does not fit: the repetition drops its bar first, then the
 * [accounts] shrink down to their minimum, and only then the category, down to its own. With a [repetition] that
 * still does not fit, the names give up their minimums too, so that it stays whole.
 * [fixed] is the width of everything that does not shrink, gaps included.
 */
internal fun splitSupportLine(
    available: Int,
    fixed: Int,
    repetition: SupportLineSlot?,
    accounts: List<SupportLineSlot>,
    category: SupportLineSlot?,
): SupportLineSplit {
    val repetitionNatural = repetition?.natural ?: 0
    val accountsNatural = accounts.sumOf { it.natural }
    val categoryNatural = category?.natural ?: 0
    val total = fixed + repetitionNatural + accountsNatural + categoryNatural
    if (total <= available) return SupportLineSplit(false, accounts.map { it.natural }, categoryNatural)
    val saved = if (repetition != null) maxOf(0, repetition.natural - repetition.min) else 0
    val compact = saved > 0
    var overflow = total - saved - available
    var accountWidths = accounts.map { it.natural }
    if (overflow > 0) {
        accountWidths = shrink(accounts, overflow)
        overflow -= accountsNatural - accountWidths.sum()
    }
    val categoryWidth = when {
        category == null -> 0
        overflow > 0 -> maxOf(minOf(category.min, category.natural), category.natural - overflow)
        else -> category.natural
    }
    overflow -= categoryNatural - categoryWidth
    if (repetition != null && overflow > 0) {
        val names = shrink(accountWidths.map { SupportLineSlot(it, 0) }, overflow)
        overflow -= accountWidths.sum() - names.sum()
        return SupportLineSplit(compact, names, maxOf(0, categoryWidth - maxOf(0, overflow)))
    }
    return SupportLineSplit(compact, accountWidths, categoryWidth)
}

private fun shrink(slots: List<SupportLineSlot>, overflow: Int): List<Int> {
    val widths = slots.map { it.natural }.toMutableList()
    var left = overflow
    while (left > 0) {
        val room = slots.indices.filter { widths[it] > slots[it].min }
        if (room.isEmpty()) break
        val share = maxOf(1, left / room.size)
        for (index in room) {
            val cut = minOf(share, widths[index] - slots[index].min, left)
            widths[index] -= cut
            left -= cut
            if (left == 0) break
        }
    }
    return widths
}
