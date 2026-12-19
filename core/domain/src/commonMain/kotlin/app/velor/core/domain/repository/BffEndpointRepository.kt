package app.velor.core.domain.repository

import app.velor.core.domain.model.bff.BffOverrideResult
import kotlinx.coroutines.flow.Flow

/**
 * Base URL of the BFF. It comes from the build; in develop it can be replaced at runtime,
 * while in production the override is always ignored.
 */
interface BffEndpointRepository {
    val isOverrideAllowed: Boolean

    val baseUrl: Flow<String>

    /** Current base URL, or an empty string when the environment has no BFF configured. */
    suspend fun getBaseUrl(): String

    suspend fun getOverride(): String?

    suspend fun setOverride(url: String): BffOverrideResult

    suspend fun clearOverride()
}
