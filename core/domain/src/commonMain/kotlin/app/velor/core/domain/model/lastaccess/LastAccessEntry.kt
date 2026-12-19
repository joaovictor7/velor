package app.velor.core.domain.model.lastaccess

data class LastAccessEntry(
    val day: Int,
    val sigla: String,
    val name: String,
    val amountCents: Long,
)
