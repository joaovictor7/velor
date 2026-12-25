@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.data.provider

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun pretendOffline(): Unit =
    js("{ Object.defineProperty(navigator, 'onLine', { configurable: true, get: () => false }); }")

private fun restoreOnLine(): Unit = js("{ delete navigator.onLine; }")

class WebNetworkProviderTest {

    @Test
    fun aBrowserThatSaysItIsOfflineStillLetsACallBeTried() {
        pretendOffline()
        try {
            val provider = NetworkProviderImpl()

            assertFalse(provider.internetIsConnected)
            assertTrue(provider.canTryInternet)
        } finally {
            restoreOnLine()
        }
    }
}
