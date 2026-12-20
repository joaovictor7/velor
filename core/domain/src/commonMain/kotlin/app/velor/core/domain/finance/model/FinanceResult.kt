package app.velor.core.domain.finance.model

sealed interface FinanceResult<out T> {
    data class Success<out T>(val value: T) : FinanceResult<T>

    data class Failure(val error: FinanceError) : FinanceResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.value

    fun errorOrNull(): FinanceError? = (this as? Failure)?.error
}

internal fun <T> T.success(): FinanceResult<T> = FinanceResult.Success(this)

internal fun FinanceError.failure(): FinanceResult<Nothing> = FinanceResult.Failure(this)

internal inline fun <T, R> FinanceResult<T>.flatMap(transform: (T) -> FinanceResult<R>): FinanceResult<R> =
    when (this) {
        is FinanceResult.Success -> transform(value)
        is FinanceResult.Failure -> this
    }
