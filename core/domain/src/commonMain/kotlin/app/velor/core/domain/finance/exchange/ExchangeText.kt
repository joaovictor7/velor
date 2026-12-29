package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import kotlin.time.Instant

internal fun String.cleanedForExchange(multiline: Boolean = false): String {
    val out = StringBuilder(length)
    for (index in indices) {
        val char = this[index]
        when {
            char.isHighSurrogate() -> if (getOrNull(index + 1)?.isLowSurrogate() == true) out.append(char)
            char.isLowSurrogate() -> if (getOrNull(index - 1)?.isHighSurrogate() == true) out.append(char)
            multiline && (char == '\n' || char == '\r' || char == '\t') -> out.append(char)
            char < ' ' || char == '\u007F' -> out.append(' ')
            else -> out.append(char)
        }
    }
    return out.toString()
}

private fun <T> FinanceResult<T>.valueOr(fallback: T): T = (this as? FinanceResult.Success)?.value ?: fallback

internal fun FinancialAccount.cleaned(): FinancialAccount = copy(
    name = name.cleanedForExchange(),
    sigla = sigla.cleanedForExchange(),
    institutionIspb = institutionIspb?.cleanedForExchange(),
).let { it.validated().valueOr(it) }

internal fun Category.cleaned(): Category = copy(
    name = name.cleanedForExchange(),
    sigla = sigla.cleanedForExchange(),
    systemKey = systemKey?.cleanedForExchange(),
).let { it.validated().valueOr(it) }

internal fun Tag.cleaned(): Tag = copy(name = name.cleanedForExchange()).let { it.validated().valueOr(it) }

internal fun TransactionSeries.cleaned(): TransactionSeries =
    copy(description = description.cleanedForExchange(multiline = true)).let { it.validated().valueOr(it) }

internal fun FinancialTransaction.cleaned(): FinancialTransaction =
    copy(description = description.cleanedForExchange(multiline = true)).let { it.validated().valueOr(it) }

internal fun FinancialAccount.clampedTo(now: Instant) = copy(
    archivedAt = archivedAt?.let { minOf(it, now) },
    createdAt = minOf(createdAt, now),
    updatedAt = minOf(updatedAt, now),
)

internal fun Category.clampedTo(now: Instant) =
    copy(createdAt = minOf(createdAt, now), updatedAt = minOf(updatedAt, now))

internal fun Tag.clampedTo(now: Instant) =
    copy(createdAt = minOf(createdAt, now), updatedAt = minOf(updatedAt, now))

internal fun TransactionSeries.clampedTo(now: Instant) =
    copy(createdAt = minOf(createdAt, now), updatedAt = minOf(updatedAt, now))

internal fun FinancialTransaction.clampedTo(now: Instant) =
    copy(createdAt = minOf(createdAt, now), updatedAt = minOf(updatedAt, now))
