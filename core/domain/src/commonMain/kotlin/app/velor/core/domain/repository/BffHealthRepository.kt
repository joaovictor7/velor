package app.velor.core.domain.repository

import app.velor.core.domain.model.bff.BffHealthResult

/** Probes the BFF `/health` endpoint without credentials. */
interface BffHealthRepository {
    /** Checks [baseUrl] when given, so a candidate can be tested before it is saved, or the current base URL. */
    suspend fun check(baseUrl: String? = null): BffHealthResult
}
