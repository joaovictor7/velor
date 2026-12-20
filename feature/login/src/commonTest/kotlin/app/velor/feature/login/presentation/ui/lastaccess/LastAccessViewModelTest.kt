package app.velor.feature.login.presentation.ui.lastaccess

import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.DeletionRequest
import app.velor.core.domain.model.auth.DeletionStage
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LastAccessViewModelTest : BaseTest() {

    private val snapshot = LastAccessSnapshot("user-1", YearMonth(2026, 6), null, emptyList(), emptyList())
    private val snapshots = mock<LastAccessSnapshotRepository>()
    private val noticeRepository = mock<AccountNoticeRepository>()

    private fun viewModel(deletions: List<DeletionRequest>): LastAccessViewModel {
        everySuspend { snapshots.getSnapshot() } returns snapshot
        everySuspend { noticeRepository.get() } returns AccountNotices(deletions = deletions)
        return LastAccessViewModel(snapshots, FakeFinanceClock(), noticeRepository)
    }

    @Test
    fun `GIVEN a summary of a user without a deletion WHEN opening THEN it is shown`() {
        val viewModel = viewModel(emptyList())

        assertIs<LastAccessState.Recorded>(viewModel.state.value)
    }

    @Test
    fun `GIVEN a summary of a user whose deletion is confirmed WHEN opening THEN the sample is shown`() {
        val viewModel = viewModel(listOf(DeletionRequest("user-1", DeletionStage.Confirmed)))

        assertEquals(LastAccessState.Sample, viewModel.state.value)
    }

    @Test
    fun `GIVEN a confirmed deletion of another user WHEN opening THEN the summary is shown`() {
        val viewModel = viewModel(listOf(DeletionRequest("user-2", DeletionStage.Confirmed)))

        assertIs<LastAccessState.Recorded>(viewModel.state.value)
    }
}
