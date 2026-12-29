package app.velor.core.domain.finance.model

import kotlin.time.Instant

data class Tag(
    val id: String,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    fun validated(): FinanceResult<Tag> {
        val normalized = copy(name = name.trim())
        val invalid = normalized.name.isEmpty() || normalized.name.length > FinanceLimits.NAME_MAX_LENGTH
        return if (invalid) FinanceError.InvalidName.failure() else normalized.success()
    }
}
