package app.velor.feature.login.presentation.ui.devserver.viewmodel

internal sealed interface DevServerResult {
    val isSuccess: Boolean get() = this is Reachable || this is Saved || this is Restored

    data object Reachable : DevServerResult
    data class Unhealthy(val httpStatus: Int) : DevServerResult
    data object Unreachable : DevServerResult
    data object InvalidUrl : DevServerResult
    data object NotConfigured : DevServerResult
    data object NotAllowed : DevServerResult
    data object Saved : DevServerResult
    data object Restored : DevServerResult
}
