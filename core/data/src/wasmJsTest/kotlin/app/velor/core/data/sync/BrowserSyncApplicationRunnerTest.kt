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

class BrowserSyncApplicationRunnerTest {

    @Test
    fun theNetworkComingBackStartsASync() {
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

        goOnline()

        assertEquals(1, resumed)
    }
}
