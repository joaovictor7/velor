package app.velor.feature.settings.presentation.ui.dataexchange

import app.velor.core.domain.finance.sync.SyncFailure
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.exchange.ExportResult
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.domain.finance.usecase.PrepareFinanceImportUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.ExchangeScenario
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.ui.file.PickResult
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.ImportDataScreenAnalytic
import app.velor.feature.settings.presentation.ui.dataimport.ImportStep
import app.velor.feature.settings.presentation.ui.dataimport.ImportViewModel
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ImportViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val storage = FakeFinanceStorage()
    private val status = MutableStateFlow(syncStatus())
    private val data = FakeFinanceData(emptySnapshot())
    private val clock = FakeFinanceClock(ExchangeScenario.today, ExchangeScenario.now)
    private val series = FakeTransactionSeriesRepository()

    private suspend fun backup(): ByteArray {
        val source = FakeFinanceData(usedSnapshot())
        val exported = ExportFinanceDataUseCase(series, source, clock, UnconfinedTestDispatcher())()
        return (exported as ExportResult.Ready).data.bytes
    }

    private fun viewModel() = ImportViewModel(
        analyticSender = analyticSender,
        prepareImport = PrepareFinanceImportUseCase(data, clock, UnconfinedTestDispatcher()),
        applyImport = ApplyFinanceImportUseCase(
            series, data, clock, CompleteMonthlyOccurrencesUseCase(series, clock, SequentialIdGenerator()),
            UnconfinedTestDispatcher(),
        ),
        storage = storage,
        syncStatus = status,
        runSync = {},
        asyncTaskUtils = AsyncTaskUtils(analyticSender, ImportDataScreenAnalytic),
    )

    private fun ImportViewModel.pick(bytes: ByteArray, name: String = "velor.zip") {
        choose()
        picked(PickResult.Picked(name, bytes))
    }

    @Test
    fun `GIVEN the first screen WHEN the picker is cancelled THEN nothing changes`() = runTest {
        val viewModel = viewModel()

        viewModel.choose()
        assertTrue(viewModel.uiState.value.pickRequested)
        viewModel.picked(PickResult.Cancelled)

        assertEquals(ImportStep.Choose, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.pickRequested)
    }

    @Test
    fun `GIVEN a valid backup WHEN picked THEN shows the preview with new records`() = runTest {
        val viewModel = viewModel()

        viewModel.pick(backup())

        val step = assertIs<ImportStep.Ready>(viewModel.uiState.value.step)
        assertTrue(step.preview.summary.transactions.created > 0)
        assertEquals("velor.zip", step.fileName)
    }

    @Test
    fun `GIVEN a preview WHEN the second picker is cancelled THEN the preview stays`() = runTest {
        val viewModel = viewModel()
        viewModel.pick(backup())
        val before = viewModel.uiState.value.step

        viewModel.choose()
        viewModel.picked(PickResult.Cancelled)

        assertEquals(before, viewModel.uiState.value.step)
    }

    @Test
    fun `GIVEN a preview WHEN confirming twice THEN writes once and ends done`() = runTest {
        val viewModel = viewModel()
        viewModel.pick(backup())

        viewModel.confirm()
        viewModel.confirm()

        assertIs<ImportStep.Done>(viewModel.uiState.value.step)
        assertEquals(1, data.writes)
    }

    @Test
    fun `GIVEN a backup already in the app WHEN picked THEN says there is nothing new`() = runTest {
        data.snapshot = usedSnapshot()
        val viewModel = viewModel()

        viewModel.pick(backup())

        assertIs<ImportStep.NothingNew>(viewModel.uiState.value.step)
    }

    @Test
    fun `GIVEN a file that is not a backup WHEN picked THEN shows it as invalid`() = runTest {
        val viewModel = viewModel()

        viewModel.pick(ByteArray(64) { 7 })

        val step = assertIs<ImportStep.InvalidFile>(viewModel.uiState.value.step)
        assertEquals(ImportIssueReason.NotAZip, step.reason)
    }

    @Test
    fun `GIVEN picker answers WHEN too large or unreadable THEN each has its own state`() = runTest {
        val viewModel = viewModel()
        viewModel.choose()
        viewModel.picked(PickResult.TooLarge(40_000_000))
        assertEquals(ImportStep.TooLarge, viewModel.uiState.value.step)

        viewModel.choose()
        viewModel.picked(PickResult.Unreadable)
        assertEquals(ImportStep.Unreadable, viewModel.uiState.value.step)
    }

    @Test
    fun `GIVEN a preview WHEN the open database is another user THEN reports the change and writes nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.pick(backup())
            data.openOwner = snapshotOf(emptySnapshot(), "b").owner

            viewModel.confirm()

            assertEquals(ImportStep.StorageChanged, viewModel.uiState.value.step)
            assertEquals(0, data.writes)
        }

    @Test
    fun `GIVEN a failing write WHEN confirming THEN keeps the preview marked as failed and can retry`() = runTest {
        val viewModel = viewModel()
        viewModel.pick(backup())
        data.writeFailure = IllegalStateException("disk")

        viewModel.confirm()

        val failed = assertIs<ImportStep.Ready>(viewModel.uiState.value.step)
        assertTrue(failed.failed)
        data.writeFailure = null
        viewModel.confirm()
        assertIs<ImportStep.Done>(viewModel.uiState.value.step)
    }

    @Test
    fun `GIVEN a database not ready WHEN confirming THEN shows unavailable`() = runTest {
        val viewModel = viewModel()
        viewModel.pick(backup())
        data.writeFailure = FinanceStorageUnavailableException(FinanceStorageState.Opening)

        viewModel.confirm()

        assertEquals(ImportStep.Unavailable, viewModel.uiState.value.step)
    }

    @Test
    fun `GIVEN a preview WHEN the user switches THEN the preview is dropped`() = runTest {
        val viewModel = viewModel()
        viewModel.pick(backup())

        storage.switchUser()

        assertEquals(ImportStep.Choose, viewModel.uiState.value.step)
    }

    @Test
    fun `GIVEN data only in memory WHEN applying THEN shows what is left until everything is sent`() = runTest {
        storage.keepsDataOnDevice = false
        val viewModel = viewModel()
        viewModel.pick(backup())
        status.value = syncStatus(sendable = 3, phase = SyncPhase.Offline)

        viewModel.confirm()
        assertEquals(3, (viewModel.uiState.value.step as ImportStep.Sending).remaining)
        status.value = syncStatus()

        assertTrue(viewModel.uiState.value.step is ImportStep.Done)
    }

    @Test
    fun `GIVEN data only in memory WHEN sending fails for lack of network THEN keeps the reason`() = runTest {
        storage.keepsDataOnDevice = false
        val viewModel = viewModel()
        viewModel.pick(backup())
        status.value = syncStatus(sendable = 3, phase = SyncPhase.Failed).copy(failure = SyncFailure.Network)

        viewModel.confirm()

        val step = viewModel.uiState.value.step as ImportStep.Sending
        assertEquals(SyncPhase.Failed, step.phase)
        assertEquals(SyncFailure.Network, step.failure)
    }

    @Test
    fun `GIVEN data only in memory never received WHEN picked THEN nothing is planned`() = runTest {
        storage.keepsDataOnDevice = false
        status.value = syncStatus(synced = false)
        val viewModel = viewModel()

        viewModel.pick(backup())

        assertEquals(ImportStep.Unavailable, viewModel.uiState.value.step)
    }
}
