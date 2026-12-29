package app.velor.feature.categories.presentation.ui.tags.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Tag
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.TagsScreenAnalytic
import app.velor.feature.categories.presentation.TEST_NOW
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TagsViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val trip = Tag("t1", "Viagem", TEST_NOW, TEST_NOW)

    private fun viewModel(tags: Flow<List<Tag>>, unsent: Flow<Set<String>> = flowOf(emptySet())) = TagsViewModel(
        analyticSender = analyticSender,
        tags = tags,
        unsentIds = unsent,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TagsScreenAnalytic),
    )

    @Test
    fun `GIVEN tags WHEN observed THEN each one says whether it is still to be sent`() {
        val unsent = MutableStateFlow(setOf("t1"))
        val viewModel = viewModel(flowOf(listOf(trip)), unsent)

        assertEquals(TagsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(listOf(TagItem("t1", "Viagem", unsent = true)), viewModel.uiState.value.tags)

        unsent.value = emptySet()

        assertEquals(listOf(TagItem("t1", "Viagem")), viewModel.uiState.value.tags)
    }

    @Test
    fun `GIVEN a failed reading WHEN retried THEN the list comes back`() {
        var fail = true
        val viewModel = viewModel(flow { if (fail) error("disk") else emit(listOf(trip)) })
        assertEquals(TagsStatus.Error, viewModel.uiState.value.status)

        fail = false
        viewModel.retry()

        assertEquals(TagsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(1, viewModel.uiState.value.tags.size)
    }

    @Test
    fun `GIVEN the list WHEN adding or opening a tag THEN it goes to the form and to the report`() = runTest {
        val viewModel = viewModel(flowOf(listOf(trip)))
        val events = mutableListOf<TagsUiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiEvent.toList(events) }

        viewModel.newTag()
        viewModel.openTag("t1")

        assertEquals(
            listOf(TagEditNavKey(), TagReportNavKey("t1")),
            events.map { (it as TagsUiEvent.NavigateTo).navigationModel.navKey },
        )
    }
}
