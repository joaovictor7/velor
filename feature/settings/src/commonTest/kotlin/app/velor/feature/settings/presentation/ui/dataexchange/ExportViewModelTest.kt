package app.velor.feature.settings.presentation.ui.dataexchange

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.ExchangeScenario
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.ui.file.HandOffResult
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.ExportDataScreenAnalytic
import app.velor.feature.settings.presentation.component.message
import app.velor.feature.settings.presentation.ui.dataexport.DeliveryKind
import app.velor.feature.settings.presentation.ui.dataexport.ExportStep
import app.velor.feature.settings.presentation.ui.dataexport.ExportViewModel
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.issue_unread_records
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExportViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val storage = FakeFinanceStorage()
    private val data = FakeFinanceData(usedSnapshot())

    private fun viewModel() = ExportViewModel(
        analyticSender = analyticSender,
        exportData = ExportFinanceDataUseCase(
            FakeTransactionSeriesRepository(),
            data,
            FakeFinanceClock(ExchangeScenario.today, ExchangeScenario.now),
            UnconfinedTestDispatcher(),
        ),
        storage = storage,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, ExportDataScreenAnalytic),
    )

    @Test
    fun `GIVEN a database with data WHEN generating THEN the file is ready with the counts`() = runTest {
        val viewModel = viewModel()

        viewModel.generate()

        val state = viewModel.uiState.value
        assertEquals(ExportStep.Ready, state.step)
        assertTrue(state.file!!.bytes.isNotEmpty())
        assertTrue(state.file!!.name.endsWith(".zip"))
        assertTrue(state.counts!!.transactions > 0)
    }

    @Test
    fun `GIVEN rows that could not be read WHEN generating THEN the export is refused with the unread records message`() =
        runTest {
            data.snapshot = usedSnapshot().withUnreadRecords()
            val viewModel = viewModel()

            viewModel.generate()

            val state = viewModel.uiState.value
            assertEquals(ExportStep.Failed, state.step)
            assertNull(state.file)
            assertEquals(ImportIssueReason.UnreadRecords, state.issues.single().reason)
            assertEquals(Res.string.issue_unread_records, state.issues.single().reason.message())
        }

    @Test
    fun `GIVEN a database not ready WHEN generating THEN shows unavailable and hands out no file`() = runTest {
        data.readFailure = FinanceStorageUnavailableException(FinanceStorageState.Opening)
        val viewModel = viewModel()

        viewModel.generate()

        assertEquals(ExportStep.Unavailable, viewModel.uiState.value.step)
        assertNull(viewModel.uiState.value.file)
    }

    @Test
    fun `GIVEN an unexpected failure WHEN generating THEN shows the error and retrying works`() = runTest {
        data.readFailure = IllegalStateException("boom")
        val viewModel = viewModel()
        viewModel.generate()
        assertEquals(ExportStep.Error, viewModel.uiState.value.step)

        data.readFailure = null
        viewModel.generate()

        assertEquals(ExportStep.Ready, viewModel.uiState.value.step)
    }

    @Test
    fun `GIVEN a ready file WHEN asking twice to deliver THEN only the first request stands`() = runTest {
        val viewModel = viewModel()
        viewModel.generate()

        viewModel.requestSave()
        viewModel.requestShare(null)

        assertEquals(DeliveryKind.Save, viewModel.uiState.value.request?.kind)
    }

    @Test
    fun `GIVEN a delivery WHEN it is cancelled THEN the request ends without a message`() = runTest {
        val viewModel = viewModel()
        viewModel.generate()
        viewModel.requestShare(null)

        viewModel.delivered(HandOffResult.Cancelled)

        assertNull(viewModel.uiState.value.request)
        assertNull(viewModel.uiState.value.lastDelivery)
        viewModel.requestSave()
        viewModel.delivered(HandOffResult.Done)
        assertEquals(HandOffResult.Done, viewModel.uiState.value.lastDelivery)
    }

    @Test
    fun `GIVEN a ready file WHEN the user switches THEN the file is dropped`() = runTest {
        val viewModel = viewModel()
        viewModel.generate()
        assertNotNull(viewModel.uiState.value.file)

        storage.switchUser()

        assertEquals(ExportStep.Intro, viewModel.uiState.value.step)
        assertNull(viewModel.uiState.value.file)
    }
}
