package app.velor.feature.settings.presentation.ui.sync.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.sync.PendingByType
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.profile.ProfileNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.SyncScreenAnalytic
import app.velor.feature.settings.presentation.message.SyncMessage
import app.velor.feature.settings.presentation.model.PendingItem
import app.velor.feature.settings.presentation.model.PendingKind
import app.velor.feature.settings.presentation.model.SyncStatusUi
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SyncViewModelTest : BaseTest() {

    private val status = MutableStateFlow(ui(SyncPhase.Pending, sendable = 3))
    private val messenger = RecordingMessenger<SyncMessage>()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private var runs = 0
    private var outcome: SyncOutcome = SyncOutcome.Completed(emptyList())

    private fun ui(phase: SyncPhase, sendable: Int = 0) =
        SyncStatusUi(phase, failure = null, sendable = sendable, lastSync = null, attention = false)

    private fun viewModel(dataOnDevice: Boolean = true) = SyncViewModel(
        analyticSender = analyticSender,
        runSync = { runs++; outcome },
        status = status,
        messenger = messenger,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, SyncScreenAnalytic),
        dataOnDevice = dataOnDevice,
    )

    @Test
    fun `the state says when the data is not kept on the device`() {
        assertFalse(viewModel(dataOnDevice = false).uiState.value.dataOnDevice)
    }

    @Test
    fun `the state follows the status`() {
        val viewModel = viewModel()
        assertEquals(SyncPhase.Pending, viewModel.uiState.value.status?.phase)

        status.value = ui(SyncPhase.Offline, sendable = 3)

        assertEquals(SyncPhase.Offline, viewModel.uiState.value.status?.phase)
        assertEquals(3, viewModel.uiState.value.status?.sendable)
    }

    @Test
    fun `the state carries the split of what is waiting by type and drops the empty ones`() {
        status.value = ui(SyncPhase.Pending, sendable = 4).copy(byType = PendingByType(entries = 3, categories = 1))

        val state = viewModel().uiState.value.status

        assertEquals(
            listOf(PendingItem(PendingKind.Entries, 3), PendingItem(PendingKind.Categories, 1)),
            state?.pendingItems,
        )
    }

    @Test
    fun `tags waiting to be sent are listed by themselves`() {
        status.value = ui(SyncPhase.Pending, sendable = 2).copy(byType = PendingByType(tags = 2))

        assertEquals(listOf(PendingItem(PendingKind.Tags, 2)), viewModel().uiState.value.status?.pendingItems)
    }

    @Test
    fun `without a split by type no item is listed`() {
        assertEquals(emptyList(), viewModel().uiState.value.status?.pendingItems)
    }

    @Test
    fun `sync now runs the engine and announces a completed run`() = runTest {
        val viewModel = viewModel()

        viewModel.syncNow()

        assertEquals(1, runs)
        assertEquals(listOf(SyncMessage.Done), messenger.shown.map { it.message })
    }

    @Test
    fun `without internet the tap only shows the offline notice and never runs the engine`() = runTest {
        val viewModel = viewModel()
        status.value = ui(SyncPhase.Offline, sendable = 3)

        viewModel.syncNow()

        assertEquals(0, runs)
        assertEquals(listOf(SyncMessage.Offline), messenger.shown.map { it.message })
    }

    @Test
    fun `an offline answer shows the offline notice and a run with refused rows shows nothing`() = runTest {
        val viewModel = viewModel()
        outcome = SyncOutcome.Offline

        viewModel.syncNow()

        assertEquals(1, runs)
        assertEquals(listOf(SyncMessage.Offline), messenger.shown.map { it.message })

        outcome = SyncOutcome.Completed(listOf(rejected()))
        viewModel.syncNow()

        assertEquals(1, messenger.shown.size)
    }

    @Test
    fun `while running the button does nothing`() = runTest {
        val viewModel = viewModel()
        status.value = ui(SyncPhase.Running, sendable = 3)

        viewModel.syncNow()

        assertEquals(0, runs)
    }

    @Test
    fun `with the e-mail not confirmed the button opens the profile instead of syncing`() = runTest {
        val viewModel = viewModel()
        status.value = ui(SyncPhase.EmailNotVerified, sendable = 3)

        viewModel.uiEvent.test {
            viewModel.syncNow()
            assertEquals(SyncUiEvent.NavigateTo(NavigationModel(ProfileNavKey)), awaitItem())
        }
        assertEquals(0, runs)
    }

    private fun rejected() = app.velor.core.domain.finance.usecase.RejectedItem(
        app.velor.core.domain.finance.sync.SyncTable.CATEGORY,
        "c1",
        emptyList(),
    )
}
