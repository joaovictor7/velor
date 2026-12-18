package app.velor.core.network.util

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.provider.BuildConfigProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

class ApiCallUtils(
    private val buildConfigProvider: BuildConfigProvider,
    private val dispatcherProvider: DispatcherProvider
) {

    suspend fun <T> executeApiCall(onRemoteCall: suspend () -> T) =
        withContext(dispatcherProvider.io) {
            if (buildConfigProvider.buildConfig.flavor == Flavor.DEVELOP) {
                delay(fakeCallDelay)
            }
            onRemoteCall()
        }

    private companion object {
        val fakeCallDelay = 1.seconds
    }
}