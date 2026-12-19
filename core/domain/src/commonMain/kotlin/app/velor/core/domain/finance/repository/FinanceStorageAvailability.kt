package app.velor.core.domain.finance.repository

/** Whether this platform has the local financial database; the web has none in v1. */
fun interface FinanceStorageAvailability {
    fun isAvailable(): Boolean
}
