@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.data.sync

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.SyncTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal class BrowserSyncApplicationRunner(
    private val storage: FinanceStorage,
    private val store: SyncLocalStore,
    private val trigger: SyncTrigger,
    dispatchers: DispatcherProvider,
) : ApplicationRunner {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)
    private var pending = false

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onCreate() {
        val leaveGuard = createLeaveGuard()
        onPageHidden { if (pending) trigger.onAppResumed() }
        onPageVisible { trigger.onAppResumed() }
        onBackOnline { trigger.onAppResumed() }
        scope.launch {
            storage.state
                .flatMapLatest { if (it == FinanceStorageState.Ready) store.observePendingCount() else flowOf(0) }
                .map { it > 0 }
                .distinctUntilChanged()
                .collect {
                    pending = it
                    if (it) addLeaveGuard(leaveGuard) else removeLeaveGuard(leaveGuard)
                }
        }
    }
}

private fun onPageHidden(action: () -> Unit): Unit =
    js("document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'hidden') action() })")

private fun onPageVisible(action: () -> Unit): Unit =
    js("document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') action() })")

private fun onBackOnline(action: () -> Unit): Unit = js("window.addEventListener('online', () => action())")

private fun createLeaveGuard(): JsAny = js("(event) => { event.preventDefault(); event.returnValue = ''; }")

private fun addLeaveGuard(guard: JsAny): Unit = js("window.addEventListener('beforeunload', guard)")

private fun removeLeaveGuard(guard: JsAny): Unit = js("window.removeEventListener('beforeunload', guard)")
