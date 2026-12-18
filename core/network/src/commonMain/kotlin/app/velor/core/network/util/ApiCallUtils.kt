package app.velor.core.network.util

import app.velor.core.common.provider.DispatcherProvider
import kotlinx.coroutines.withContext

class ApiCallUtils(
    private val dispatcherProvider: DispatcherProvider
) {

    suspend fun <T> executeApiCall(onRemoteCall: suspend () -> T) =
        withContext(dispatcherProvider.io) {
            onRemoteCall()
        }
}
