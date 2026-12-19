package app.velor.core.domain.model.bff

sealed interface BffHealthResult {
    data object Ok : BffHealthResult
    data class Unhealthy(val httpStatus: Int) : BffHealthResult
    data object Unreachable : BffHealthResult
    data object InvalidUrl : BffHealthResult
    data object NotConfigured : BffHealthResult
}
