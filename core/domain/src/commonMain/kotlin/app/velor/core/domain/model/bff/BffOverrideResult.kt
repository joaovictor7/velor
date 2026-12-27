package app.velor.core.domain.model.bff

sealed interface BffOverrideResult {
    data object Saved : BffOverrideResult
    data object InvalidUrl : BffOverrideResult
    data object NotAllowed : BffOverrideResult
}
