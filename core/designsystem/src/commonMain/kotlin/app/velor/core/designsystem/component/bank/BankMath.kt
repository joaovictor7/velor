package app.velor.core.designsystem.component.bank

internal const val MIN_BANK_COLUMNS = 2
internal const val MAX_BANK_COLUMNS = 4

internal fun bankColumns(availableWidth: Float, tileWidth: Float, gap: Float): Int =
    ((availableWidth + gap) / (tileWidth + gap)).toInt().coerceIn(MIN_BANK_COLUMNS, MAX_BANK_COLUMNS)
