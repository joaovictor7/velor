package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import kotlinx.coroutines.CompletableDeferred
import app.velor.core.domain.finance.repository.TagRepository
import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.presentation.testAccount
import app.velor.feature.transactions.presentation.testCategory
import app.velor.feature.transactions.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val LIMIT = 20

class TransactionEditTagsTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), testAccount("b", "Beta")))
    private val categories = FakeCategoryRepository(listOf(testCategory("food")))
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val tags = FakeTagRepository(listOf(tag("trip", "Viagem França"), tag("work", "Obra")))
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val ids = SequentialIdGenerator()

    private fun tag(id: String, name: String) = Tag(id, name, TEST_NOW, TEST_NOW)

    private fun viewModel(
        key: TransactionEditNavKey = TransactionEditNavKey(),
        savedState: SavedStateHandle = SavedStateHandle(),
        tagWrites: TagRepository = tags,
    ) = TransactionEditViewModel(
        key = key,
        analyticSender = analyticSender,
        accounts = accounts,
        categories = categories,
        transactions = transactions,
        institutions = FakeInstitutionRepository(),
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accounts, transactions),
            clock,
            Dispatchers.Unconfined,
        ),
        seriesRepository = seriesRepository,
        saveTransaction = SaveTransactionUseCase(transactions, accounts, categories, clock, tags = tags),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        createSeries = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, ids, tags = tags),
        undoCreateSeries = UndoCreateSeriesUseCase(seriesRepository, transactions, clock),
        editSeries = EditSeriesOccurrenceUseCase(
            seriesRepository, transactions, accounts, categories, clock, tags = tags,
        ),
        convertToSeries = ConvertToSeriesUseCase(
            seriesRepository, transactions, accounts, categories, clock, ids, tags = tags,
        ),
        editAdjustment = EditBalanceAdjustmentUseCase(transactions, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        formFactory = EntryFormFactory(GetDefaultEntryAccountUseCase(accounts, transactions)),
        observeTags = ObserveTagsUseCase(tags),
        saveTag = SaveTagUseCase(tagWrites, clock, ids),
        messenger = messenger,
        clock = clock,
        ids = ids,
        interpretQuickEntry = InterpretQuickEntryUseCase(),
        quickEntryContext = GetQuickEntryContextUseCase(
            accounts, categories, transactions, clock, Dispatchers.Unconfined,
        ),
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
        savedState = savedState,
    )

    private val TransactionEditViewModel.form get() = uiState.value.form

    private fun TransactionEditViewModel.fill(description: String = "hotel") {
        "5000".forEach { typeKey("$it") }
        selectCategory("food", fromTile = true)
        setDescription(description)
    }

    private fun TransactionEditViewModel.openTags(query: String = "") {
        setPicker(EntryPicker.Tags)
        setTagQuery(query)
    }

    private suspend fun storeEntry(vararg tagIds: String) =
        transactions.upsert(testTransaction("e1").copy(tagIds = tagIds.toList()))

    private suspend fun seedSeries(kind: SeriesKind) {
        val installment = kind == SeriesKind.INSTALLMENT
        val rows = (1..3).map { number ->
            testTransaction("o$number", seriesId = "s", settled = number == 1).copy(
                occurrenceMonth = if (installment) null else kotlinx.datetime.YearMonth(2026, 4 + number),
                installmentNumber = number.takeIf { installment },
                date = LocalDate(2026, 4 + number, 10),
                tagIds = listOf("work"),
            )
        }
        val series = TransactionSeries(
            id = "s", kind = kind, accountId = "a", categoryId = "food",
            amountCents = if (installment) -3_000L else -1_000L,
            installments = if (installment) 3 else null, startDate = LocalDate(2026, 5, 10),
            tagIds = listOf("work"), description = "mercado", createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        seriesRepository.apply(SeriesWrite(series = series, upserts = rows, at = TEST_NOW))
    }

    private suspend fun seriesTags() =
        transactions.getBySeries("s").sortedBy { it.id }.map { it.tagIds.sorted() }

    @Test
    fun `GIVEN a new entry WHEN tags are marked and unmarked THEN the chosen ones are saved`() = runTest {
        val viewModel = viewModel()
        viewModel.fill()
        viewModel.openTags()

        viewModel.toggleTag("trip")
        viewModel.toggleTag("work")
        viewModel.toggleTag("work")

        assertEquals(listOf("Viagem França"), viewModel.uiState.value.chosenTags.map { it.name })
        viewModel.save()
        assertEquals(listOf("trip"), transactions.stored.single().tagIds)
    }

    @Test
    fun `GIVEN the tag sheet WHEN searching without accents THEN the list narrows and resets on reopening`() {
        val viewModel = viewModel()

        viewModel.openTags("  franca ")

        assertEquals(listOf("trip"), viewModel.uiState.value.pickerTags.map { it.id })
        viewModel.setPicker(null)
        viewModel.setPicker(EntryPicker.Tags)
        assertEquals("", viewModel.uiState.value.tagQuery)
        assertEquals(2, viewModel.uiState.value.pickerTags.size)
    }

    @Test
    fun `GIVEN a new name WHEN created THEN it is stored, marked and the search is cleared`() = runTest {
        val viewModel = viewModel()
        viewModel.openTags("Viagem Chile")
        assertEquals("Viagem Chile", viewModel.uiState.value.creatableTagName)

        viewModel.createTag()

        val created = tags.stored.single { it.name == "Viagem Chile" }
        assertEquals(listOf(created.id), viewModel.form.tagIds)
        assertEquals("", viewModel.uiState.value.tagQuery)
        assertNull(viewModel.uiState.value.tagProblem)
        assertFalse(viewModel.uiState.value.creatingTag)
    }

    @Test
    fun `GIVEN an existing name in other case and accents WHEN typed THEN creating is not offered`() {
        val viewModel = viewModel()

        viewModel.openTags("VIAGEM FRANCA")

        assertNull(viewModel.uiState.value.creatableTagName)
        viewModel.createTag()
        assertEquals(2, tags.stored.size)
        assertTrue(viewModel.form.tagIds.isEmpty())
    }

    @Test
    fun `GIVEN a failing storage WHEN creating a tag THEN the problem shows and nothing is marked`() {
        val viewModel = viewModel()
        viewModel.openTags("Chile")
        tags.failure = IllegalStateException("disk")

        viewModel.createTag()

        assertEquals(TagProblem.CreateFailed, viewModel.uiState.value.tagProblem)
        assertEquals("Chile", viewModel.uiState.value.tagQuery)
        assertTrue(messenger.shown.isEmpty())
        assertFalse(viewModel.uiState.value.creatingTag)
        assertTrue(viewModel.form.tagIds.isEmpty())
    }

    @Test
    fun `GIVEN twenty tags WHEN one more is marked or created THEN it is refused until one is unmarked`() = runTest {
        repeat(LIMIT + 1) { tags.upsert(tag("n$it", "Tag $it")) }
        val viewModel = viewModel()
        viewModel.openTags()
        repeat(LIMIT) { viewModel.toggleTag("n$it") }
        assertNull(viewModel.uiState.value.tagProblem)

        viewModel.toggleTag("n$LIMIT")

        assertEquals(LIMIT, viewModel.form.tagIds.size)
        assertEquals(TagProblem.Limit, viewModel.uiState.value.tagProblem)
        viewModel.toggleTag("n0")
        assertNull(viewModel.uiState.value.tagProblem)
        viewModel.toggleTag("n$LIMIT")
        viewModel.setTagQuery("Nova")
        viewModel.createTag()
        assertEquals(TagProblem.Limit, viewModel.uiState.value.tagProblem)
        assertTrue(tags.stored.none { it.name == "Nova" })
    }

    @Test
    fun `GIVEN a hidden tag id WHEN filling up to the limit THEN it does not count and gives up its place on save`() = runTest {
        repeat(LIMIT) { tags.upsert(tag("n$it", "Tag $it")) }
        storeEntry(*(listOf("gone") + List(LIMIT - 1) { "n$it" }).toTypedArray())
        val viewModel = viewModel(TransactionEditNavKey(transactionId = "e1"))
        viewModel.openTags()

        viewModel.toggleTag("n${LIMIT - 1}")

        assertNull(viewModel.uiState.value.tagProblem)
        assertEquals(LIMIT, viewModel.uiState.value.chosenTags.size)
        viewModel.save()
        assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
        assertEquals(List(LIMIT) { "n$it" }.sorted(), transactions.get("e1")!!.tagIds.sorted())
    }

    @Test
    fun `GIVEN a tagged entry WHEN another field is edited THEN the tags are preserved`() = runTest {
        storeEntry("trip", "gone")
        val viewModel = viewModel(TransactionEditNavKey(transactionId = "e1"))
        assertFalse(viewModel.uiState.value.dirty)

        viewModel.setDescription("outra")
        viewModel.save()

        assertEquals(listOf("gone", "trip"), transactions.get("e1")!!.tagIds.sorted())
    }

    @Test
    fun `GIVEN a tagged entry WHEN duplicated THEN the copy takes the tags`() = runTest {
        storeEntry("trip")
        val viewModel = viewModel(TransactionEditNavKey(duplicateOfId = "e1"))

        assertEquals(listOf("trip"), viewModel.form.tagIds)
        viewModel.save()

        assertEquals(listOf("trip"), transactions.stored.single { it.id != "e1" }.tagIds)
    }

    @Test
    fun `GIVEN a tagged entry WHEN a repeat card is applied THEN the tags are not taken`() = runTest {
        transactions.upsert(
            testTransaction("e1", date = LocalDate(2026, 5, 1))
                .copy(description = "mercado zona", tagIds = listOf("trip")),
        )
        val viewModel = viewModel()
        viewModel.setDescription("merc")

        viewModel.applyRepeat(viewModel.uiState.value.quick.repeats.first())

        assertEquals("Mercado zona", viewModel.form.description)
        assertTrue(viewModel.form.tagIds.isEmpty())
    }

    @Test
    fun `GIVEN a marked tag WHEN the entry becomes a transfer THEN it is saved without tags`() {
        val viewModel = viewModel()
        viewModel.fill()
        viewModel.openTags()
        viewModel.toggleTag("trip")
        viewModel.setPicker(null)
        viewModel.setType(TransactionType.TRANSFER)

        viewModel.save()

        val saved = transactions.stored.single()
        assertEquals(TransactionType.TRANSFER, saved.type)
        assertTrue(saved.tagIds.isEmpty())
    }

    private fun tagOccurrence(id: String, scope: SeriesScope) {
        val viewModel = viewModel(TransactionEditNavKey(transactionId = id, editsSeries = true))
        if (scope != SeriesScope.THIS_ONLY) viewModel.selectScope(scope)
        viewModel.openTags()
        viewModel.toggleTag("trip")
        viewModel.save()
    }

    @Test
    fun `GIVEN an installment WHEN tagging only this THEN the others are left alone`() = runTest {
        seedSeries(SeriesKind.INSTALLMENT)

        tagOccurrence("o2", SeriesScope.THIS_ONLY)

        assertEquals(listOf(listOf("work"), listOf("trip", "work"), listOf("work")), seriesTags())
    }

    @Test
    fun `GIVEN an installment WHEN tagging all THEN the whole purchase takes the tag`() = runTest {
        seedSeries(SeriesKind.INSTALLMENT)

        tagOccurrence("o2", SeriesScope.WHOLE_SERIES)

        assertEquals(List(3) { listOf("trip", "work") }, seriesTags())
    }

    @Test
    fun `GIVEN a tag marked in only this WHEN changing to all THEN the whole purchase takes it`() = runTest {
        seedSeries(SeriesKind.INSTALLMENT)
        val viewModel = viewModel(TransactionEditNavKey(transactionId = "o2", editsSeries = true))
        viewModel.openTags()

        viewModel.toggleTag("trip")
        viewModel.selectScope(SeriesScope.WHOLE_SERIES)
        viewModel.save()

        assertEquals(List(3) { listOf("trip", "work") }, seriesTags())
    }

    @Test
    fun `GIVEN a monthly series WHEN tagging only this THEN only that occurrence takes the tag`() = runTest {
        seedSeries(SeriesKind.MONTHLY)

        tagOccurrence("o2", SeriesScope.THIS_ONLY)

        assertEquals(listOf(listOf("work"), listOf("trip", "work"), listOf("work")), seriesTags())
    }

    @Test
    fun `GIVEN a monthly series WHEN tagging this and the next THEN the earlier one is left alone`() = runTest {
        seedSeries(SeriesKind.MONTHLY)

        tagOccurrence("o2", SeriesScope.THIS_AND_NEXT)

        assertEquals(listOf(listOf("work"), listOf("trip", "work"), listOf("trip", "work")), seriesTags())
    }

    @Test
    fun `GIVEN a monthly series WHEN tagging this and the previous THEN the paid one takes the tag too`() = runTest {
        seedSeries(SeriesKind.MONTHLY)

        tagOccurrence("o2", SeriesScope.THIS_AND_PREVIOUS)

        assertEquals(listOf(listOf("trip", "work"), listOf("trip", "work"), listOf("work")), seriesTags())
        assertEquals(listOf("work"), seriesRepository.stored.single().tagIds)
    }

    @Test
    fun `GIVEN a monthly series WHEN tagging all THEN every occurrence and the series take the tag`() = runTest {
        seedSeries(SeriesKind.MONTHLY)

        tagOccurrence("o2", SeriesScope.WHOLE_SERIES)

        assertEquals(List(3) { listOf("trip", "work") }, seriesTags())
        assertEquals(listOf("trip", "work"), seriesRepository.stored.single().tagIds.sorted())
    }

    private suspend fun seedDifferentTags() {
        seedSeries(SeriesKind.MONTHLY)
        val june = transactions.getBySeries("s").single { it.id == "o3" }
        transactions.upsert(june.copy(tagIds = listOf("trip")))
    }

    @Test
    fun `GIVEN months with different tags WHEN tagging all THEN they end up like the open one`() = runTest {
        seedDifferentTags()
        tags.upsert(tag("home", "Casa"))
        val viewModel = viewModel(TransactionEditNavKey(transactionId = "o2", editsSeries = true))
        viewModel.selectScope(SeriesScope.WHOLE_SERIES)
        viewModel.openTags()

        viewModel.toggleTag("home")
        viewModel.save()

        assertEquals(List(3) { listOf("home", "work") }, seriesTags())
    }

    @Test
    fun `GIVEN a tag marked again WHEN saving in all THEN the other months take it`() = runTest {
        seedDifferentTags()
        val viewModel = viewModel(TransactionEditNavKey(transactionId = "o2", editsSeries = true))
        viewModel.selectScope(SeriesScope.WHOLE_SERIES)
        viewModel.openTags()

        viewModel.toggleTag("work")
        viewModel.toggleTag("work")
        viewModel.save()

        assertEquals(List(3) { listOf("work") }, seriesTags())
    }

    @Test
    fun `GIVEN months with different tags WHEN saving all without touching tags THEN each keeps its own`() = runTest {
        seedDifferentTags()
        val viewModel = viewModel(TransactionEditNavKey(transactionId = "o2", editsSeries = true))
        viewModel.selectScope(SeriesScope.WHOLE_SERIES)

        viewModel.setDescription("feira")
        viewModel.save()

        assertEquals(listOf(listOf("work"), listOf("work"), listOf("trip")), seriesTags())
    }

    @Test
    fun `GIVEN a marked tag WHEN it is deleted with the form open THEN it leaves the field and saving works`() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            viewModel.openTags()
            viewModel.toggleTag("trip")

            tags.delete("trip", TEST_NOW)

            assertTrue(viewModel.uiState.value.chosenTags.isEmpty())
            assertEquals(listOf("work"), viewModel.uiState.value.pickerTags.map { it.id })
            viewModel.toggleTag("trip")
            viewModel.save()
            assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
            assertEquals(1, transactions.stored.size)
        }

    @Test
    fun `GIVEN a kept draft with tags WHEN the screen is recreated THEN the tags come back`() {
        val savedState = SavedStateHandle()
        val first = viewModel(TransactionEditNavKey(entryId = "new"), savedState)
        first.openTags()
        first.toggleTag("trip")

        val restored = viewModel(TransactionEditNavKey(entryId = "new"), savedState)

        assertEquals(listOf("trip"), restored.form.tagIds)
    }

    @Test
    fun `GIVEN a tag still being created WHEN saving THEN the entry is never stored without it`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slow = object : TagRepository by tags {
            override suspend fun upsert(tag: Tag) {
                gate.await()
                tags.upsert(tag)
            }
        }
        val viewModel = viewModel(tagWrites = slow)
        viewModel.fill()
        viewModel.openTags("Chile")
        viewModel.createTag()
        viewModel.setPicker(null)

        viewModel.save()
        assertTrue(transactions.stored.isEmpty())
        gate.complete(Unit)
        viewModel.save()

        val created = tags.stored.single { it.name == "Chile" }
        assertEquals(listOf(created.id), transactions.stored.single().tagIds)
    }

    @Test
    fun `GIVEN the tag sheet closed WHEN the creation fails THEN a message tells it`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val failing = object : TagRepository by tags {
            override suspend fun upsert(tag: Tag) {
                gate.await()
                throw IllegalStateException("disk")
            }
        }
        val viewModel = viewModel(tagWrites = failing)
        viewModel.openTags("Chile")
        viewModel.createTag()
        viewModel.setPicker(null)

        gate.complete(Unit)

        assertEquals(listOf(TransactionMessage.TagCreateFailed), messenger.shown.map { it.message })
        assertNull(viewModel.uiState.value.tagProblem)
        assertFalse(viewModel.uiState.value.creatingTag)
    }
}
