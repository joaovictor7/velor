package app.velor.core.data.repository

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.velor.contract.ApiRoutes
import app.velor.contract.institution.InstitutionDto
import app.velor.contract.institution.InstitutionsResponse
import app.velor.core.common.provider.DispatcherProvider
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.velor.core.common.serialization.velorJson
import kotlin.coroutines.cancellation.CancellationException

private const val NOT_MODIFIED = 304
private const val HTTPS_SCHEME = "https://"

internal class InstitutionRepositoryImpl(
    private val client: BffClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
    private val preferences: PreferenceDataSource,
    private val auth: AuthRepository,
    private val dispatchers: DispatcherProvider,
    private val keepsDataOnDevice: Boolean,
) : InstitutionRepository {

    private val catalog = MutableStateFlow<InstitutionCatalog?>(null)
    private val cacheLock = Mutex()
    private val revalidateLock = Mutex()
    private var revalidated = false

    override fun observeCatalog(): Flow<InstitutionCatalog> = channelFlow {
        loadCache()
        launch {
            auth.authState.map { it is AuthState.SignedIn }.distinctUntilChanged().collect { signedIn ->
                if (signedIn) revalidate()
            }
        }
        catalog.filterNotNull().distinctUntilChanged().collect { send(it) }
    }.flowOn(dispatchers.default)

    private suspend fun loadCache() {
        if (catalog.value != null) return
        cacheLock.withLock {
            if (catalog.value != null) return@withLock
            val loaded = readStored()?.toCatalog() ?: InstitutionCatalog.Unavailable
            catalog.update { it ?: loaded }
        }
    }

    private suspend fun revalidate() = revalidateLock.withLock {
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
        } catch (error: ApiError) {
            return@withLock
        }
        revalidated = true
        catalog.value = fresh.toCatalog()
        saveCopy(fresh)
    }

    private suspend fun readStored(): InstitutionsResponse? = if (!keepsDataOnDevice) null else try {
        val raw = preferences.getData { it.cached() }.first()
        raw?.let { json.decodeFromString(InstitutionsResponse.serializer(), it) }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        null
    }

    private suspend fun saveCopy(response: InstitutionsResponse) {
        // Never store it on the web: from 4 KB on, DataStore writes its file empty there and every setting is lost.
        if (!keepsDataOnDevice) return
        try {
            preferences.setData(CACHE_KEY, json.encodeToString(InstitutionsResponse.serializer(), response))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            return
        }
    }

    private fun Preferences.cached() = this[CACHE_KEY]

    private companion object {
        val CACHE_KEY = stringPreferencesKey("institutions_cache")
        val json = velorJson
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
