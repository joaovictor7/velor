package app.velor.core.designsystem.component.installment

/** The [highlighted] installments that exist in a series of [total], in order. */
internal fun validHighlights(highlighted: Set<Int>, total: Int): List<Int> =
    highlighted.filter { it in 1..total }.sorted()

internal fun List<Int>.isContinuous(): Boolean = isNotEmpty() && last() - first() == size - 1
