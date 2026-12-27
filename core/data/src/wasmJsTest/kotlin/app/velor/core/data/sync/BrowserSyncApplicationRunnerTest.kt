@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.data.sync

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.testing.finance.FakeSyncLocalStore
import kotlinx.coroutines.Dispatchers
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals

private fun goOnline(): Unit = js("{ window.dispatchEvent(new Event('online')); }")

private fun changeVisibility(state: String): Unit = js(
    "{ Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => state }); " +
        "document.dispatchEvent(new Event('visibilitychange')); delete document.visibilityState; }",
)

class BrowserSyncApplicationRunnerTest {

    @Test
    fun theNetworkComingBackStartsASync() {
        val resumed = startRunner()

        goOnline()

        assertEquals(1, resumed())
    }

    @Test
    fun theTabBecomingVisibleAgainStartsASync() {
        val resumed = startRunner()

        changeVisibility("visible")

        assertEquals(1, resumed())
    }

    @Test
    fun hidingTheTabWithNothingPendingStartsNoSync() {
        val resumed = startRunner()

        changeVisibility("hidden")

        assertEquals(0, resumed())
    }

    private fun startRunner(): () -> Int {
        var resumed = 0
        val trigger = object : SyncTrigger {
            override fun onAppResumed() {
                resumed++
            }
        }
        val dispatchers = object : DispatcherProvider {
            override val io = Dispatchers.Unconfined
            override val main = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
        BrowserSyncApplicationRunner(FakeStorage(), FakeSyncLocalStore(), trigger, dispatchers).onCreate()
        return { resumed }
    }
}
