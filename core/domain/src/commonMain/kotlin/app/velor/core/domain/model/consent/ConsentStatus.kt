package app.velor.core.domain.model.consent

data class ConsentStatus(val pending: List<ConsentVersion>) {
    val required get() = pending.isNotEmpty()
}
