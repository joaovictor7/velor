package app.velor.core.designsystem.component.progress

internal const val DENSE_MARKS_ABOVE = 24

internal fun clampFraction(value: Float): Float = if (value.isNaN()) 0f else value.coerceIn(0f, 1f)

internal fun filledMarks(current: Int, total: Int): Int = current.coerceIn(0, total.coerceAtLeast(0))

internal fun isDense(total: Int): Boolean = total > DENSE_MARKS_ABOVE

internal fun installmentFraction(current: Int, total: Int): Float =
    if (total <= 0) 0f else filledMarks(current, total).toFloat() / total
