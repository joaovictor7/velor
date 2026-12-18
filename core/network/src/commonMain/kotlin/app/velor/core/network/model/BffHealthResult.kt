package app.velor.core.network.model

sealed interface BffHealthResult {
    data object Ok : BffHealthResult
    data class Unhealthy(val httpStatus: Int) : BffHealthResult
    data object Unreachable : BffHealthResult
    data object InvalidUrl : BffHealthResult
    data object NotConfigured : BffHealthResult
}
