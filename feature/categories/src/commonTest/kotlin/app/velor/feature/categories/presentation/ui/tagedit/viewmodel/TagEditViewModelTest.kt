package app.velor.feature.categories.presentation.ui.tagedit.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.usecase.DeleteTagUseCase
import app.velor.core.domain.finance.usecase.GetTagUsageUseCase
import app.velor.core.domain.finance.usecase.RestoreTagUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.TagEditScreenAnalytic
import app.velor.feature.categories.presentation.TEST_NOW
import app.velor.feature.categories.presentation.TEST_TODAY
import app.velor.feature.categories.presentation.message.TagMessage
import app.velor.feature.categories.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TagEditViewModelTest : BaseTest() {

    private val tags = FakeTagRepository(listOf(Tag("t1", "Viagem", TEST_NOW, TEST_NOW)))
    private val transactions = FakeFinancialTransactionRepository()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val ids = SequentialIdGenerator()
    private val messenger = RecordingMessenger<TagMessage>()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(tagId: String? = null) = TagEditViewModel(
        tagId = tagId,
        analyticSender = analyticSender,
        tags = tags,
        saveTag = SaveTagUseCase(tags, clock, ids),
        deleteTag = DeleteTagUseCase(tags, clock),
        restoreTag = RestoreTagUseCase(tags, clock),
        tagUsage = GetTagUsageUseCase(transactions),
        messenger = messenger,
        ids = ids,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TagEditScreenAnalytic),
    )

    @Test
    fun `GIVEN a new tag WHEN named and saved THEN it is stored`() {
        val viewModel = viewModel()
        viewModel.setName("Obra")
        assertTrue(viewModel.uiState.value.dirty)

        viewModel.save()

        assertEquals(listOf("Viagem", "Obra"), tags.stored.map { it.name })
        assertTrue(viewModel.uiState.value.formStatus.closed)
    }

    @Test
    fun `GIVEN a long name WHEN typed THEN it stops at forty characters`() {
        val viewModel = viewModel()

        viewModel.setName("x".repeat(60))

        assertEquals(40, viewModel.uiState.value.name.length)
    }

    @Test
    fun `GIVEN a stored tag WHEN renamed THEN it keeps its id`() {
        val viewModel = viewModel("t1")
        assertEquals("Viagem", viewModel.uiState.value.name)
        assertFalse(viewModel.uiState.value.dirty)

        viewModel.setName("Viagem Chile")
        viewModel.save()

        assertEquals("Viagem Chile", tags.stored.single { it.id == "t1" }.name)
    }

    @Test
    fun `GIVEN a repeated name WHEN saved THEN the field shows the error until it changes`() {
        val viewModel = viewModel()
        viewModel.setName("VIAGEM")

        viewModel.save()

        assertTrue(viewModel.uiState.value.duplicateName)
        assertEquals(1, tags.stored.size)
        viewModel.setName("Outra")
        assertFalse(viewModel.uiState.value.duplicateName)
    }

    @Test
    fun `GIVEN a tag in use WHEN deletion is asked and confirmed THEN it says the count and can be undone`() =
        runTest {
            transactions.upsert(testTransaction("a", "food").copy(tagIds = listOf("t1")))
            transactions.upsert(testTransaction("b", "food").copy(tagIds = listOf("t1")))
            transactions.upsert(testTransaction("c", "food"))
            val viewModel = viewModel("t1")

            viewModel.requestDelete()

            assertEquals(2, viewModel.uiState.value.deleteUsage)
            assertEquals(1, tags.stored.size)

            viewModel.confirmDelete()

            assertTrue(viewModel.uiState.value.deleted)
            assertTrue(tags.stored.isEmpty())
            assertEquals(3, transactions.stored.size)
            assertEquals(TagMessage.Deleted, messenger.shown.single().message)
            messenger.shown.single().undo?.invoke()
            assertEquals(listOf("Viagem"), tags.stored.map { it.name })
        }

    @Test
    fun `GIVEN the confirmation WHEN dismissed THEN nothing is deleted`() {
        val viewModel = viewModel("t1")
        viewModel.requestDelete()

        viewModel.dismissDelete()
        viewModel.confirmDelete()

        assertNull(viewModel.uiState.value.deleteUsage)
        assertFalse(viewModel.uiState.value.deleted)
        assertEquals(1, tags.stored.size)
    }

    @Test
    fun `GIVEN a failing storage WHEN saving and deleting THEN it says so`() {
        val viewModel = viewModel("t1")
        viewModel.requestDelete()
        tags.failure = IllegalStateException("disk")

        viewModel.confirmDelete()

        assertEquals(TagMessage.Failed, messenger.shown.single().message)
        viewModel.setName("Outra")
        viewModel.save()
        assertTrue(viewModel.uiState.value.saveFailed)
    }

    @Test
    fun `GIVEN a tag that no longer exists WHEN opened THEN it says not found`() {
        assertTrue(viewModel("gone").uiState.value.notFound)
    }
}
