package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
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
import app.velor.feature.transactions.domain.quickentry.QE_ACCOUNTS
import app.velor.feature.transactions.domain.quickentry.QE_CATEGORIES
import app.velor.feature.transactions.domain.quickentry.QuickEntryWarning
import app.velor.feature.transactions.domain.quickentry.qeTransaction
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import app.velor.core.domain.finance.rule.SeriesScope
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase

class TransactionEditQuickEntryTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(QE_ACCOUNTS)
    private val categories = FakeCategoryRepository(QE_CATEGORIES)
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val institutions = FakeInstitutionRepository()
    private val ids = SequentialIdGenerator()

    private fun seriesViewModel(id: String, scope: SeriesScope) =
        viewModel(TransactionEditNavKey(transactionId = id, editsSeries = true)).also { it.selectScope(scope) }

    private fun viewModel(
        key: TransactionEditNavKey = TransactionEditNavKey(),
        accounts: FakeFinancialAccountRepository = this.accounts,
    ) = TransactionEditViewModel(
        key = key,
        analyticSender = analyticSender,
        accounts = accounts,
        categories = categories,
        transactions = transactions,
        institutions = institutions,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accounts, transactions),
            clock,
            Dispatchers.Unconfined,
        ),
        seriesRepository = seriesRepository,
        saveTransaction = SaveTransactionUseCase(transactions, accounts, categories, clock, tags = FakeTagRepository()),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        createSeries = CreateSeriesUseCase(
            seriesRepository, accounts, categories, clock, ids, tags = FakeTagRepository(),
        ),
        undoCreateSeries = UndoCreateSeriesUseCase(seriesRepository, transactions, clock),
        editSeries = EditSeriesOccurrenceUseCase(
            seriesRepository, transactions, accounts, categories, clock, tags = FakeTagRepository(),
        ),
        convertToSeries = ConvertToSeriesUseCase(
            seriesRepository,
            transactions,
            accounts,
            categories,
            clock,
            SequentialIdGenerator(),
            tags = FakeTagRepository(),
        ),
        editAdjustment = EditBalanceAdjustmentUseCase(transactions, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        formFactory = EntryFormFactory(GetDefaultEntryAccountUseCase(accounts, transactions)),
        observeTags = ObserveTagsUseCase(FakeTagRepository()),
        saveTag = SaveTagUseCase(FakeTagRepository(), clock, ids),
        messenger = messenger,
        clock = clock,
        ids = ids,
        interpretQuickEntry = InterpretQuickEntryUseCase(),
        quickEntryContext = GetQuickEntryContextUseCase(
            accounts, categories, transactions, clock, Dispatchers.Unconfined,
        ),
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
        savedState = SavedStateHandle(),
    )

    private val TransactionEditViewModel.form get() = uiState.value.form

    private fun TransactionEditViewModel.type(digits: String) =
        digits.forEach { typeKey("$it") }

    private fun TransactionEditViewModel.write(text: String) {
        setDescription(text)
        applyQuickEntry()
    }

    @Test
    fun `GIVEN a typed line WHEN nothing is applied THEN the form keeps its values and only the card shows`() {
        val vm = viewModel()

        vm.setDescription("mercado 160 inter")

        assertEquals(0L, vm.form.amount.magnitudeCents)
        assertEquals("bb", vm.form.accountId)
        assertNotNull(vm.uiState.value.quickPreview)
        assertEquals("mercado 160 inter", vm.form.description)
    }

    @Test
    fun `GIVEN a typed line WHEN applied THEN the same form is filled and the card goes away`() {
        val vm = viewModel()
        vm.setDescription("mercado 160 inter")

        vm.applyQuickEntry()

        assertEquals(16_000L, vm.form.amount.magnitudeCents)
        assertEquals("Mercado", vm.form.description)
        assertEquals("in", vm.form.accountId)
        assertEquals(DefaultCategory.GROCERIES.key, vm.form.categoryId)
        assertNull(vm.uiState.value.quickPreview)
    }

    @Test
    fun `GIVEN a pending suggestion WHEN submitted twice THEN the first applies and the second saves`() {
        val vm = viewModel()

        vm.submitDescription("mercado 160 inter")

        assertEquals(16_000L, vm.form.amount.magnitudeCents)
        assertEquals("Mercado", vm.form.description)
        assertTrue(transactions.stored.isEmpty())

        vm.submitDescription(vm.form.description)

        assertEquals(1, transactions.stored.size)
        assertEquals("Mercado", transactions.stored.single().description)
    }

    @Test
    fun `GIVEN no suggestion WHEN submitted THEN the entry is saved at once`() {
        val vm = viewModel()
        vm.selectCategory(DefaultCategory.GROCERIES.key)
        vm.type("500")

        vm.submitDescription("Padaria")

        assertEquals("Padaria", transactions.stored.single().description)
    }

    @Test
    fun `GIVEN a pizza line WHEN applied THEN the cleaned description is not read as a new amount`() {
        val vm = viewModel()

        vm.write("2 pizzas 80")

        assertEquals(8_000L, vm.form.amount.magnitudeCents)
        assertEquals("2 pizzas", vm.form.description)
        assertNull(vm.uiState.value.quickPreview)
    }

    @Test
    fun `GIVEN an account picked by hand WHEN the text names another THEN the hand choice stays`() {
        val vm = viewModel()
        vm.setPicker(EntryPicker.Account)
        vm.selectAccount("nu")
        vm.setDescription("mercado 160 inter")

        assertTrue(vm.uiState.value.quickPreview!!.pieces.none { it is QuickPiece.Account })
        vm.applyQuickEntry()

        assertEquals("nu", vm.form.accountId)
        assertEquals(16_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN an amount typed by hand WHEN the text has another THEN the typed amount stays`() {
        val vm = viewModel()
        vm.type("5000")
        vm.setDescription("mercado 160 inter")

        vm.applyQuickEntry()

        assertEquals(5_000L, vm.form.amount.magnitudeCents)
        assertEquals("in", vm.form.accountId)
    }

    @Test
    fun `GIVEN an applied line WHEN the text is cleared THEN the card goes away and the filled form stays`() {
        val vm = viewModel()
        vm.write("mercado 160 inter")

        vm.setDescription("mercado 170 inter")
        assertNotNull(vm.uiState.value.quickPreview)
        vm.setDescription("")

        assertNull(vm.uiState.value.quick.draft)
        assertNull(vm.uiState.value.quickPreview)
        assertEquals(16_000L, vm.form.amount.magnitudeCents)
        assertEquals("in", vm.form.accountId)
    }

    @Test
    fun `GIVEN an applied line WHEN the amount is edited in the text and applied again THEN it follows the text`() {
        val vm = viewModel()
        vm.write("mercado 160 inter")

        vm.write("mercado 170 inter")

        assertEquals(17_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN an applied line WHEN the amount is then typed by hand THEN a second apply keeps it`() {
        val vm = viewModel()
        vm.write("mercado 160 inter")
        vm.eraseKey()

        vm.write("mercado 170 inter")

        assertEquals(1_600L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN two numbers WHEN typed THEN the warning is on the draft in plain codes`() {
        val vm = viewModel()

        vm.setDescription("mercado 160 50")

        assertTrue(QuickEntryWarning.AmbiguousAmount in vm.uiState.value.quick.draft!!.warnings)
        assertNotNull(vm.uiState.value.quickPreview)
    }

    @Test
    fun `GIVEN only a number WHEN typed THEN nothing is understood`() {
        val vm = viewModel()

        vm.setDescription("160")

        assertNull(vm.uiState.value.quickPreview)
    }

    @Test
    fun `GIVEN a total in installments WHEN applied THEN the repeat is set and saving creates the series with undo`() =
        runTest {
            val vm = viewModel()

            vm.write("mercado 3x 900 inter")

            assertEquals(EntryRepeat.Installments, vm.form.repeat)
            assertEquals("3", vm.form.installmentCount)
            assertEquals(InstallmentAmountMode.Total, vm.form.installmentMode)
            assertEquals(90_000L, vm.form.amount.magnitudeCents)
            vm.save()
            assertEquals(TransactionMessage.InstallmentsSaved, messenger.shown.single().message)
            assertEquals(3, transactions.stored.size)
            messenger.shown.single().undo!!.invoke()
            assertTrue(transactions.stored.isEmpty())
        }

    @Test
    fun `GIVEN an installment each WHEN applied THEN the mode is per installment`() {
        val vm = viewModel()

        vm.write("celular 3x de 300")

        assertEquals(InstallmentAmountMode.PerInstallment, vm.form.installmentMode)
        assertEquals(30_000L, vm.form.amount.magnitudeCents)
        assertEquals(90_000L, vm.form.installmentTotalCents)
    }

    @Test
    fun `GIVEN a transfer line WHEN applied THEN the type and both accounts come from the text`() {
        val vm = viewModel()

        vm.write("transferi 500 do inter para poupança")

        assertEquals(TransactionType.TRANSFER, vm.form.type)
        assertEquals("in", vm.form.accountId)
        assertEquals("po", vm.form.counterAccountId)
        assertEquals(50_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN exactly two active accounts WHEN a withdrawal text without account is applied THEN the destination stays empty`() {
        val vm = viewModel(accounts = FakeFinancialAccountRepository(QE_ACCOUNTS.take(2)))

        vm.write("saquei 200")

        assertEquals(TransactionType.TRANSFER, vm.form.type)
        assertNull(vm.form.counterAccountId)
        assertNotNull(vm.form.accountId)
    }

    @Test
    fun `GIVEN exactly two active accounts WHEN a deposit text without account is applied THEN the destination stays empty`() {
        val vm = viewModel(accounts = FakeFinancialAccountRepository(QE_ACCOUNTS.take(2)))

        vm.write("depositei 300")

        assertEquals(TransactionType.TRANSFER, vm.form.type)
        assertNull(vm.form.counterAccountId)
    }

    @Test
    fun `GIVEN exactly two active accounts WHEN a withdrawal names one account THEN the other side stays empty`() {
        val vm = viewModel(accounts = FakeFinancialAccountRepository(QE_ACCOUNTS.take(2)))

        vm.write("saquei 200 do inter")

        assertEquals("in", vm.form.accountId)
        assertNull(vm.form.counterAccountId)
    }

    @Test
    fun `GIVEN exactly two active accounts WHEN a transfer text names both THEN both come from the text`() {
        val vm = viewModel(accounts = FakeFinancialAccountRepository(QE_ACCOUNTS.take(2)))

        vm.write("transferi 500 do inter para nubank")

        assertEquals("in", vm.form.accountId)
        assertEquals("nu", vm.form.counterAccountId)
    }

    @Test
    fun `GIVEN an account from the navigation WHEN the text has none THEN it stays`() {
        val vm = viewModel(TransactionEditNavKey(accountId = "nu"))

        vm.write("mercado 160")

        assertEquals("nu", vm.form.accountId)
        assertEquals(16_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN an account from the navigation WHEN only the history knows another THEN the navigation wins`() {
        val history = qeTransaction("h1", "mercado", DefaultCategory.GROCERIES.key, accountId = "dn")
        val vm = withHistory(history, TransactionEditNavKey(accountId = "nu"))

        vm.write("mercado 160")

        assertEquals("nu", vm.form.accountId)
    }

    @Test
    fun `GIVEN no account chosen WHEN the history knows one THEN it fills the account`() {
        val history = qeTransaction("h1", "mercado", DefaultCategory.GROCERIES.key, accountId = "dn")
        val vm = withHistory(history, TransactionEditNavKey())

        vm.write("mercado 160")

        assertEquals("dn", vm.form.accountId)
    }

    @Test
    fun `GIVEN an account from the navigation WHEN the text writes another THEN the written one wins`() {
        val vm = viewModel(TransactionEditNavKey(accountId = "nu"))

        vm.write("mercado 160 inter")

        assertEquals("in", vm.form.accountId)
    }

    @Test
    fun `GIVEN the type chosen by hand WHEN the text says nothing about it THEN the type and the other flow stay`() {
        val vm = viewModel()
        vm.setType(TransactionType.INCOME)

        vm.write("mercado 160")

        assertEquals(TransactionType.INCOME, vm.form.type)
        assertEquals(16_000L, vm.form.amount.magnitudeCents)
        assertNull(vm.form.expenseCategoryId)
        assertNull(vm.form.incomeCategoryId)
    }

    @Test
    fun `GIVEN the expense chosen in the menu WHEN the text says it was received THEN it becomes an income`() {
        val vm = viewModel(TransactionEditNavKey(kind = TransactionEntryKind.EXPENSE))

        vm.write("recebi 30")

        assertEquals(TransactionType.INCOME, vm.form.type)
    }

    @Test
    fun `GIVEN the expense chosen in the menu WHEN only the subject suggests an income THEN it stays an expense`() {
        val vm = viewModel(TransactionEditNavKey(kind = TransactionEntryKind.EXPENSE))

        vm.write("cashback 30")

        assertEquals(TransactionType.EXPENSE, vm.form.type)
        assertEquals(3_000L, vm.form.amount.magnitudeCents)
        val free = viewModel(TransactionEditNavKey())
        free.write("cashback 30")
        assertEquals(TransactionType.INCOME, free.form.type)
    }

    @Test
    fun `GIVEN the expense chosen in the menu WHEN only the history suggests an income THEN it stays an expense`() {
        val history = qeTransaction("h1", "aurora", DefaultCategory.SALARY.key, type = TransactionType.INCOME)
        val vm = withHistory(history, TransactionEditNavKey(kind = TransactionEntryKind.EXPENSE))

        vm.write("aurora 30")

        assertEquals(TransactionType.EXPENSE, vm.form.type)
        val free = withHistory(history, TransactionEditNavKey())
        free.write("aurora 30")
        assertEquals(TransactionType.INCOME, free.form.type)
    }

    @Test
    fun `GIVEN an income line WHEN applied THEN the income category goes to its own flow`() {
        val vm = viewModel()

        vm.write("recebi 1000 salário")

        assertEquals(TransactionType.INCOME, vm.form.type)
        assertEquals(DefaultCategory.SALARY.key, vm.form.incomeCategoryId)
        assertNull(vm.form.expenseCategoryId)
    }

    @Test
    fun `GIVEN a date chosen by hand WHEN the text has no date THEN the date stays and a written one is ignored`() {
        val vm = viewModel()
        val picked = TEST_TODAY.minus(5, DateTimeUnit.DAY)
        vm.setDate(picked)

        vm.write("mercado 160 ontem")

        assertEquals(picked, vm.form.date)
    }

    @Test
    fun `GIVEN a written date WHEN applied THEN the date follows and a future one is pending`() {
        val vm = viewModel()

        vm.write("mercado 160 dia 25")

        assertEquals(LocalDate(2026, 6, 25), vm.form.date)
        assertFalse(vm.form.settled)
    }

    @Test
    fun `GIVEN a yesterday line WHEN applied THEN it is dated yesterday and paid`() {
        val vm = viewModel()

        vm.write("mercado 160 ontem")

        assertEquals(TEST_TODAY.minus(1, DateTimeUnit.DAY), vm.form.date)
        assertTrue(vm.form.settled)
    }

    @Test
    fun `GIVEN an applied line WHEN saved THEN there is one write and the toast undo deletes it`() = runTest {
        val vm = viewModel()
        vm.write("mercado 160 inter")

        vm.save()
        vm.save()

        assertEquals(1, transactions.stored.size)
        assertEquals(-16_000L, transactions.stored.single().amountCents)
        assertEquals("Mercado", transactions.stored.single().description)
        assertEquals("in", transactions.stored.single().accountId)
        assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
        messenger.shown.single().undo!!.invoke()
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN an edit or a duplicate WHEN text is typed THEN the quick entry stays off`() = runTest {
        transactions.upsert(testTransaction("t1", amountCents = -900L))

        val edit = viewModel(TransactionEditNavKey(transactionId = "t1"))
        val duplicate = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))
        edit.setDescription("mercado 160 inter")
        duplicate.setDescription("mercado 160 inter")

        assertNull(edit.uiState.value.quickPreview)
        assertNull(duplicate.uiState.value.quickPreview)
        assertFalse(edit.uiState.value.quick.enabled)
    }

    @Test
    fun `GIVEN typed text WHEN the state and the intents print THEN the text is not in them`() {
        val vm = viewModel()
        vm.setDescription("zzpadaria 7351 inter")

        val printed = listOf(
            vm.uiState.value,
            vm.uiState.value.quick,
            vm.uiState.value.quickPreview,
            TransactionEditIntent.SetDescription("zzpadaria 7351 inter"),
            TransactionEditIntent.ApplyQuickEntry,
        ).joinToString()
        assertTrue(vm.uiState.value.quickPreview != null)
        assertFalse("zzpadaria" in printed.lowercase())
        assertFalse("7351" in printed)
    }

    private fun withHistory(
        history: FinancialTransaction,
        key: TransactionEditNavKey,
        vararg older: FinancialTransaction,
    ): TransactionEditViewModel {
        val repository = FakeFinancialTransactionRepository(listOf(history) + older)
        return TransactionEditViewModel(
            key = key,
            analyticSender = analyticSender,
            accounts = accounts,
            categories = categories,
            transactions = repository,
            institutions = institutions,
            observeLedger = ObserveLedgerUseCase(
                FakeLedgerReadingRepository(accounts, repository),
                clock,
                Dispatchers.Unconfined,
            ),
            seriesRepository = seriesRepository,
            saveTransaction = SaveTransactionUseCase(
                repository, accounts, categories, clock, tags = FakeTagRepository(),
            ),
            undoSave = UndoSaveTransactionUseCase(repository, clock),
            createSeries = CreateSeriesUseCase(
                seriesRepository, accounts, categories, clock, ids, tags = FakeTagRepository(),
            ),
            undoCreateSeries = UndoCreateSeriesUseCase(seriesRepository, repository, clock),
            editSeries = EditSeriesOccurrenceUseCase(
                seriesRepository, repository, accounts, categories, clock, tags = FakeTagRepository(),
            ),
            convertToSeries = ConvertToSeriesUseCase(
                seriesRepository,
                repository,
                accounts,
                categories,
                clock,
                SequentialIdGenerator(),
                tags = FakeTagRepository(),
            ),
            editAdjustment = EditBalanceAdjustmentUseCase(repository, clock),
            undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
            formFactory = EntryFormFactory(GetDefaultEntryAccountUseCase(accounts, repository)),
            observeTags = ObserveTagsUseCase(FakeTagRepository()),
            saveTag = SaveTagUseCase(FakeTagRepository(), clock, ids),
            messenger = messenger,
            clock = clock,
            ids = ids,
            interpretQuickEntry = InterpretQuickEntryUseCase(),
            quickEntryContext = GetQuickEntryContextUseCase(
                accounts, categories, repository, clock, Dispatchers.Unconfined,
            ),
            asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
            savedState = SavedStateHandle(),
        )
    }

    @Test
    fun `GIVEN an applied installment line WHEN a plain text is applied THEN nothing of the first one stays`() {
        val vm = viewModel()
        vm.write("celular 3x de 300")
        assertEquals(EntryRepeat.Installments, vm.form.repeat)

        vm.write("celular 900")

        assertEquals(90_000L, vm.form.amount.magnitudeCents)
        assertEquals(EntryRepeat.None, vm.form.repeat)
        assertEquals(DEFAULT_INSTALLMENT_COUNT, vm.form.installmentCount)
        assertEquals(InstallmentAmountMode.Total, vm.form.installmentMode)
    }

    @Test
    fun `GIVEN an applied income line WHEN an expense text is applied THEN it is an expense of the new category`() {
        val vm = viewModel()
        vm.write("recebi 1000 salário")
        assertEquals(TransactionType.INCOME, vm.form.type)

        vm.write("mercado 160")

        assertEquals(TransactionType.EXPENSE, vm.form.type)
        assertEquals(16_000L, vm.form.amount.magnitudeCents)
        assertEquals(DefaultCategory.GROCERIES.key, vm.form.expenseCategoryId)
        assertNull(vm.form.incomeCategoryId)
    }

    @Test
    fun `GIVEN an applied transfer line WHEN an expense text is applied THEN it is an expense`() {
        val vm = viewModel()
        vm.write("transferi 500 do inter para poupança")
        assertEquals(TransactionType.TRANSFER, vm.form.type)

        vm.write("mercado 160")

        assertEquals(TransactionType.EXPENSE, vm.form.type)
        assertEquals(16_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN an applied yesterday line WHEN a text without date is applied THEN the date is today again`() {
        val vm = viewModel()
        vm.write("mercado 50 ontem")
        assertEquals(TEST_TODAY.minus(1, DateTimeUnit.DAY), vm.form.date)

        vm.write("mercado 50")

        assertEquals(TEST_TODAY, vm.form.date)
    }

    @Test
    fun `GIVEN an applied account and category WHEN another text names none THEN they go back to what they were`() {
        val vm = viewModel()
        vm.write("mercado 160 inter")
        assertEquals("in", vm.form.accountId)

        vm.write("pets 40")

        assertEquals("bb", vm.form.accountId)
        assertEquals("pets", vm.form.expenseCategoryId)
    }

    @Test
    fun `GIVEN an account changed by hand after applying WHEN another text is applied THEN the hand choice stays`() {
        val vm = viewModel()
        vm.write("mercado 160 inter")
        vm.setPicker(EntryPicker.Account)
        vm.selectAccount("nu")

        vm.write("pets 40")

        assertEquals("nu", vm.form.accountId)
    }

    @Test
    fun `GIVEN the installment toggle tapped WHEN a text with installments is applied THEN the text still wins`() {
        val vm = viewModel()
        vm.setRepeat(EntryRepeat.Installments)

        vm.write("celular 3x de 300")

        assertEquals("3", vm.form.installmentCount)
        assertEquals(InstallmentAmountMode.PerInstallment, vm.form.installmentMode)
        assertEquals(30_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN income chosen by hand WHEN an installment each is typed THEN neither the value nor the installments apply`() {
        val vm = viewModel()
        vm.setType(TransactionType.INCOME)

        vm.setDescription("celular 3x de 300")
        val preview = vm.uiState.value.quickPreview!!
        vm.applyQuickEntry()

        assertTrue(QuickEntryWarning.InstallmentValueNotApplied in preview.warnings)
        assertEquals(0L, vm.form.amount.magnitudeCents)
        assertEquals(EntryRepeat.None, vm.form.repeat)
    }

    @Test
    fun `GIVEN the installment count chosen by hand WHEN an installment each is typed THEN neither the value nor the installments apply`() {
        val vm = viewModel()
        vm.setInstallmentCount("5")

        vm.write("celular 3x de 300")

        assertEquals(0L, vm.form.amount.magnitudeCents)
        assertEquals("5", vm.form.installmentCount)
    }

    @Test
    fun `GIVEN the transfer mode WHEN a destination only is written THEN it becomes the destination`() {
        val vm = viewModel()
        vm.setType(TransactionType.TRANSFER)

        vm.write("500 para poupança")

        assertEquals("po", vm.form.counterAccountId)
        assertEquals("bb", vm.form.accountId)
        assertEquals(50_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN the transfer mode WHEN an origin only is written THEN it becomes the origin`() {
        val vm = viewModel()
        vm.setType(TransactionType.TRANSFER)

        vm.write("500 da poupança")

        assertEquals("po", vm.form.accountId)
    }

    @Test
    fun `GIVEN the transfer mode WHEN an account without direction is written THEN no account is applied`() {
        val vm = viewModel()
        vm.setType(TransactionType.TRANSFER)

        vm.write("500 poupança")

        assertEquals("bb", vm.form.accountId)
        assertTrue(vm.form.counterAccountId != "po")
    }

    @Test
    fun `GIVEN an amount typed by hand WHEN a description with a number is typed THEN the number stays and no card shows`() {
        val vm = viewModel()
        vm.type("5000")

        vm.setDescription("iPhone 15")

        assertNull(vm.uiState.value.quickPreview)
        assertEquals("iPhone 15", vm.form.description)
        assertEquals(5_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN a digit typed and erased by hand WHEN a line with an amount is typed THEN the card shows`() {
        val vm = viewModel()
        vm.type("5")
        vm.eraseKey()

        vm.setDescription("mercado 50")

        assertNotNull(vm.uiState.value.quickPreview)
        vm.applyQuickEntry()
        assertEquals(5_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN an applied line WHEN the description grows with a word THEN the number already used is not an amount`() {
        val vm = viewModel()
        vm.write("2 pizzas 80")

        vm.setDescription("2 pizzas grandes")

        assertNull(vm.uiState.value.quickPreview)
        assertEquals(8_000L, vm.form.amount.magnitudeCents)
        vm.setDescription("2 pizzas grandes 90")
        vm.applyQuickEntry()
        assertEquals(9_000L, vm.form.amount.magnitudeCents)
        assertEquals("2 pizzas grandes", vm.form.description)
    }

    private suspend fun seedMonthlyOpenedWith(amountCents: Long) {
        val series = TransactionSeries(
            id = "s", kind = SeriesKind.MONTHLY, accountId = "nu", categoryId = "food", amountCents = -1_000L,
            description = "mercado", startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        val row = testTransaction("m1", settled = false, seriesId = "s")
            .copy(occurrenceMonth = YearMonth(2026, 6), accountId = "nu", categoryId = "food", description = "mercado",
                amountCents = amountCents)
        seriesRepository.apply(SeriesWrite(series = series, upserts = listOf(row), at = TEST_NOW))
    }

    @Test
    fun `GIVEN an occurrence with its own amount WHEN opened as this and the next THEN the form keeps its amount`() =
        runTest {
            seedMonthlyOpenedWith(-1_200L)

            val vm = seriesViewModel("m1", SeriesScope.THIS_AND_NEXT)

            assertEquals(SeriesScope.THIS_AND_NEXT, vm.uiState.value.series?.scope)
            assertEquals(1_200L, vm.uiState.value.form.amount.magnitudeCents)
            assertFalse(vm.uiState.value.dirty)
        }

    private fun cardAccounts(closingDay: Int) = FakeFinancialAccountRepository(
        QE_ACCOUNTS.map {
            if (it.id == "in") {
                it.copy(settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = closingDay)
            } else {
                it
            }
        },
    )

    @Test
    fun `GIVEN a purchase of installments that lands on the next statement WHEN the text is applied THEN the first one is not paid without a tap`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts(closingDay = 10))

            vm.write("mercado 3x 900 inter")

            assertTrue(vm.uiState.value.firstInstallmentPaysAhead)
            assertFalse(vm.form.settled)
            vm.save()
            assertEquals(3, transactions.stored.size)
            assertTrue(transactions.stored.all { !it.settled })
        }

    @Test
    fun `GIVEN installments with a future date in the text WHEN applied THEN the first one is not paid without a tap`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts(closingDay = 10))

            vm.write("mercado 3x 900 inter dia 25")

            assertEquals(LocalDate(2026, 6, 25), vm.form.date)
            assertFalse(vm.form.settled)
            vm.save()
            assertTrue(transactions.stored.all { !it.settled })
        }

    @Test
    fun `GIVEN installments awaiting this statement WHEN the text is applied THEN the first one is not paid without a tap`() {
        val vm = viewModel(accounts = cardAccounts(closingDay = 20))

        vm.write("mercado 3x 900 inter")

        assertTrue(vm.uiState.value.firstInstallmentPaysAhead)
        assertFalse(vm.form.settled)
    }

    @Test
    fun `GIVEN the paid switch turned on by hand WHEN the text changes the date THEN the switch goes back to off`() {
        val vm = viewModel(accounts = cardAccounts(closingDay = 10))
        vm.selectAccount("in")
        vm.setRepeat(EntryRepeat.Installments)
        vm.setSettled(true)
        assertTrue(vm.uiState.value.firstInstallmentPaysAhead)
        assertTrue(vm.form.settled)

        vm.write("mercado 900 ontem")

        assertEquals(TEST_TODAY.minus(1, DateTimeUnit.DAY), vm.form.date)
        assertFalse(vm.form.settled)
    }

    @Test
    fun `GIVEN an account with a closing day WHEN installments are typed THEN the default follows the account and the date`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts(closingDay = 10))

            vm.write("mercado 3x 900 inter")

            assertEquals("in", vm.form.accountId)
            assertTrue(vm.uiState.value.offersStatementChoice)
            assertFalse(vm.uiState.value.firstOnStatement)
            vm.save()
            assertEquals(
                listOf(LocalDate(2026, 6, 15), LocalDate(2026, 7, 15), LocalDate(2026, 8, 15)),
                transactions.stored.sortedBy { it.installmentNumber }.map { it.date },
            )
            assertFalse(vm.form.settled)
            assertTrue(transactions.stored.all { !it.settled })
        }

    private val perfume = qeTransaction("h1", "perfume", DefaultCategory.GROCERIES.key, accountId = "dn")

    private fun TransactionEditViewModel.fillByHand(text: String) {
        type("5000")
        selectCategory("pets", fromTile = true)
        setDescription(text)
    }

    @Test
    fun `GIVEN amount and category by hand WHEN the history has the form account THEN only the past card shows`() {
        val vm = withHistory(perfume, TransactionEditNavKey())

        vm.fillByHand("Perfume")

        assertEquals("dn", vm.form.accountId)
        assertNotNull(vm.uiState.value.quick.draft)
        assertNull(vm.uiState.value.quickPreview)
        assertEquals(listOf("perfume"), vm.uiState.value.repeatSuggestions.map { it.description })
    }

    @Test
    fun `GIVEN amount and category by hand WHEN the history has another account THEN the card shows`() {
        val rent = qeTransaction("h0", "aluguel", DefaultCategory.HOUSING.key, accountId = "nu")
        val vm = withHistory(rent, TransactionEditNavKey(), perfume)

        vm.fillByHand("Perfume")

        assertEquals("nu", vm.form.accountId)
        val pieces = vm.uiState.value.quickPreview!!.pieces
        assertEquals("dn", pieces.filterIsInstance<QuickPiece.Account>().single().id)
    }

    @Test
    fun `GIVEN an untouched category WHEN the history suggests another THEN the card shows every piece`() {
        val vm = withHistory(perfume, TransactionEditNavKey())
        vm.type("5000")

        vm.setDescription("Perfume")

        assertEquals(
            listOf(
                QuickPiece.Description("Perfume"),
                QuickPiece.Category(DefaultCategory.GROCERIES.key),
                QuickPiece.Account("dn", transfer = false),
                QuickPiece.Type(TransactionType.EXPENSE),
            ),
            vm.uiState.value.quickPreview!!.pieces,
        )
    }

    @Test
    fun `GIVEN income chosen by hand WHEN a free description is typed THEN no card shows`() {
        val vm = viewModel()
        vm.setType(TransactionType.INCOME)
        vm.type("5000")

        vm.setDescription("Perfume")

        assertNotNull(vm.uiState.value.quick.draft)
        assertNull(vm.uiState.value.quickPreview)
    }

    @Test
    fun `GIVEN a transfer chosen by hand WHEN a free description is typed THEN no card shows`() {
        val vm = viewModel()
        vm.setType(TransactionType.TRANSFER)
        vm.type("5000")

        vm.setDescription("Perfume")

        assertNotNull(vm.uiState.value.quick.draft)
        assertNull(vm.uiState.value.quickPreview)
    }

    @Test
    fun `GIVEN the written account already selected WHEN applied THEN the card shows and the name leaves the text`() {
        val vm = viewModel(TransactionEditNavKey(accountId = "in"))
        vm.type("5000")
        vm.setDescription("perfume inter")
        assertNotNull(vm.uiState.value.quickPreview)

        vm.applyQuickEntry()

        assertEquals("in", vm.form.accountId)
        assertEquals("Perfume", vm.form.description)
        assertEquals(5_000L, vm.form.amount.magnitudeCents)
        assertNull(vm.uiState.value.quickPreview)
    }

    @Test
    fun `GIVEN an applied line and a corrected amount WHEN the text loses its hints THEN no card shows`() {
        val vm = viewModel()
        vm.write("mercado 160 ontem inter")
        vm.eraseKey()

        vm.setDescription("zzz")

        assertNull(vm.uiState.value.quickPreview)
        assertEquals(TEST_TODAY.minus(1, DateTimeUnit.DAY), vm.form.date)
        assertEquals("in", vm.form.accountId)
        assertEquals(1_600L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN a description with an amount WHEN typed THEN the card shows`() {
        val vm = viewModel()

        vm.setDescription("Almoço 30")

        assertNotNull(vm.uiState.value.quickPreview)
    }
}
