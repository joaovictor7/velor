package app.velor.core.data.repository

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.velor.contract.ApiRoutes
import app.velor.contract.institution.InstitutionDto
import app.velor.contract.institution.InstitutionsResponse
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.network.BffClient
import app.velor.core.network.model.ApiError
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

private const val NOT_MODIFIED = 304
private const val HTTPS_SCHEME = "https://"

internal class InstitutionRepositoryImpl(
    private val client: BffClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
    private val preferences: PreferenceDataSource,
    private val auth: AuthRepository,
) : InstitutionRepository {

    private val catalog = MutableStateFlow<InstitutionCatalog?>(null)
    private val lock = Mutex()
    private var revalidated = false

    override fun observeCatalog(): Flow<InstitutionCatalog> = channelFlow {
        loadCache()
        launch {
            auth.authState.map { it is AuthState.SignedIn }.distinctUntilChanged().collect { signedIn ->
                if (signedIn) revalidate()
            }
        }
        catalog.filterNotNull().distinctUntilChanged().collect { send(it) }
    }

    private suspend fun loadCache() = lock.withLock {
        if (catalog.value == null) catalog.value = readStored()?.toCatalog() ?: InstitutionCatalog.Unavailable
    }

    private suspend fun revalidate() = lock.withLock {
        if (revalidated || auth.authState.value !is AuthState.SignedIn) return@withLock
        val stored = readStored()
        val fresh = try {
            apiHandlerUtils.errorHandler {
                apiCallUtils.executeApiCall {
                    client.http.get(ApiRoutes.INSTITUTIONS) {
                        stored?.let { header(HttpHeaders.IfNoneMatch, "\"${it.version}\"") }
                    }.body<InstitutionsResponse>()
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: ApiError.Server) {
            if (error.httpStatus == NOT_MODIFIED && stored != null) revalidated = true
            return@withLock
        } catch (error: Exception) {
            return@withLock
        }
        revalidated = true
        preferences.setData(CACHE_KEY, json.encodeToString(InstitutionsResponse.serializer(), fresh))
        catalog.value = fresh.toCatalog()
    }

    private suspend fun readStored(): InstitutionsResponse? {
        val raw = preferences.getData { it.cached() }.first() ?: return null
        return try {
            json.decodeFromString(InstitutionsResponse.serializer(), raw)
        } catch (error: SerializationException) {
            null
        }
    }

    private fun Preferences.cached() = this[CACHE_KEY]

    private companion object {
        val CACHE_KEY = stringPreferencesKey("institutions_cache")
        val json = Json { ignoreUnknownKeys = true }
    }
}

internal fun InstitutionsResponse.toCatalog(): InstitutionCatalog {
    val items = institutions.mapNotNull { it.toDomain() }
    return if (items.isEmpty()) InstitutionCatalog.Unavailable else InstitutionCatalog.Available(items)
}

private fun InstitutionDto.toDomain(): Institution? {
    if (ispb.isBlank() || name.isBlank()) return null
    return Institution(
        ispb = ispb,
        code = code?.toIntOrNull(),
        name = name,
        fullName = fullName,
        logoUrl = logoUrl?.takeIf { it.startsWith(HTTPS_SCHEME, ignoreCase = true) },
    )
}
