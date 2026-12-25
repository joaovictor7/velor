package app.velor.core.data.sync

import app.velor.core.common.provider.NetworkProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal fun NetworkProvider.observeConnection(every: Duration = CONNECTION_CHECK_INTERVAL): Flow<Boolean> = flow {
    while (true) {
        emit(internetIsConnected)
        delay(every)
    }
}.distinctUntilChanged()

private val CONNECTION_CHECK_INTERVAL = 3.seconds
