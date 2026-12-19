package app.velor.core.domain.model.bff

sealed interface BffOverrideResult {
    data class Saved(val baseUrl: String) : BffOverrideResult
    data object InvalidUrl : BffOverrideResult
    data object NotAllowed : BffOverrideResult
}
