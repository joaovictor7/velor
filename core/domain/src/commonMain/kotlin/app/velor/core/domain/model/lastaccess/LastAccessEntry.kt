package app.velor.core.domain.model.lastaccess

import app.velor.core.domain.finance.model.TransactionType

data class LastAccessEntry(
    val day: Int,
    val sigla: String,
    val name: String,
    val type: TransactionType,
)
