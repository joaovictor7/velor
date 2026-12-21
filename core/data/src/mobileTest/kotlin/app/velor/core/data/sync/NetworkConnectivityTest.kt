package app.velor.core.data.sync

import app.cash.turbine.test
import app.velor.core.common.provider.NetworkProvider
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class NetworkConnectivityTest {

    private class Network(var connected: Boolean) : NetworkProvider {
        override val internetIsConnected get() = connected
    }

    @Test
    fun `it emits the state now and only the changes after`() = runTest {
        val network = Network(connected = true)

        network.observeConnection(every = 3.seconds).test {
            assertEquals(true, awaitItem())
            network.connected = false
            assertEquals(false, awaitItem())
            network.connected = true
            assertEquals(true, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
