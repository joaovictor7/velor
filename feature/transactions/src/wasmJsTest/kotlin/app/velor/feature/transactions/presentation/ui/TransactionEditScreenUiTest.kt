package app.velor.feature.transactions.presentation.ui

import kotlin.time.Instant
import app.velor.feature.transactions.resources.tx_tags_whole_purchase
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.SeriesEditInfo
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.SeriesScopeReach
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.Tag
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.ImeAction
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.flow_income
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.testing.ui.PHONE_WIDTH
import app.velor.core.testing.ui.assertWhole
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.FormStatus
import app.velor.feature.transactions.presentation.ui.edit.TransactionEditScreen
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.AccountOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.CategoryOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryForm
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryRepeat
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryStatus
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_date_today
import app.velor.feature.transactions.resources.tx_date_tomorrow
import app.velor.feature.transactions.resources.tx_description
import app.velor.feature.transactions.resources.tx_repeat_never
import app.velor.feature.transactions.resources.tx_settled_expense
import app.velor.feature.transactions.resources.tx_settled_first_installment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString

private const val FULL_ROW_SHARE = 0.8f
private const val LONG_CATEGORY_NAME = "Mercado livre"
private val accountNames = listOf("Bradesco", "Caixa Econômica")

@OptIn(ExperimentalTestApi::class)
class TransactionEditScreenUiTest {
    private val intents = mutableListOf<Intent<TransactionEditIntentReceiver>>()

    private val state = TransactionEditUiState(
        status = EntryStatus.Ready,
        today = LocalDate(2026, 12, 24),
        form = EntryForm(date = LocalDate(2026, 12, 24)),
        categories = listOf("Zoo", "Alfa", "Mu").map { CategoryOption(it, it, CategoryFlow.EXPENSE) },
    )

    private val longestInstallment = state.copy(
        form = state.form.copy(
            amount = AmountInput(magnitudeCents = 99_999_999_999),
            repeat = EntryRepeat.Installments,
            installmentCount = "99",
        ),
    )
    private val withAccount = state.copy(
        form = state.form.copy(accountId = "1"),
        accounts = listOf(AccountOption(id = "1", name = accountNames.first(), sigla = "BR", archived = false)),
    )

    @Test
    fun categoriesFollowTheOrderOfTheState() = phoneUiTest {
        show(state)

        val positions = state.categories.map { onNodeWithText(it.name).fetchSemanticsNode().positionInRoot }

        assertEquals(positions, positions.sortedWith(compareBy({ it.y }, { it.x })))
    }

    @Test
    fun aHundredInThreePartsShowsTheSmallerAndTheLargerPart() = phoneUiTest {
        show(
            state.copy(
                form = state.form.copy(
                    amount = AmountInput(magnitudeCents = 10_000),
                    repeat = EntryRepeat.Installments,
                    installmentCount = "3",
                ),
                optionsOpen = true,
            ),
        )

        awaitNode(hasContentDescription("33,34", substring = true))
        onNodeWithContentDescription("33,34", substring = true)
            .assertContentDescriptionContains("33,33", substring = true)
    }

    @Test
    fun theTagSheetOfAnInstallmentSaysItAppliesToThePurchase() = phoneUiTest {
        show(tagSheet(installment = true))

        awaitNode(hasText(getString(Res.string.tx_tags_whole_purchase)))
    }

    @Test
    fun theTagSheetOfAMonthlyOccurrenceHasNoSubtitle() = phoneUiTest {
        show(tagSheet(installment = false))
        awaitNode(hasText("Viagem"))

        onNodeWithText(getString(Res.string.tx_tags_whole_purchase)).assertDoesNotExist()
    }

    private fun tagSheet(installment: Boolean) = state.copy(
        picker = EntryPicker.Tags,
        tags = listOf(Tag("trip", "Viagem", Instant.fromEpochSeconds(0), Instant.fromEpochSeconds(0))),
        series = SeriesEditInfo(
            installment = installment,
            targetId = "o1",
            stored = TransactionSeries(
                id = "s",
                kind = if (installment) SeriesKind.INSTALLMENT else SeriesKind.MONTHLY,
                accountId = "1",
                categoryId = "Alfa",
                amountCents = -1_000L,
                startDate = LocalDate(2026, 12, 24),
                createdAt = Instant.fromEpochSeconds(0),
                updatedAt = Instant.fromEpochSeconds(0),
            ),
            members = emptyList(),
            reaches = SeriesScope.entries.map { scope ->
                SeriesScopeReach(
                    scope = scope,
                    reached = emptyList(),
                    valueChangeable = emptyList(),
                    followsFuture = false,
                    available = true,
                )
            },
        ),
    )

    @Test
    fun tappingAnotherTypeAsksForIt() = phoneUiTest {
        show(state)
        val income = getString(DesignSystemRes.string.flow_income)

        awaitNode(hasText(income))
        onNodeWithText(income).performClick()

        assertTrue(TransactionEditIntent.SetType(TransactionType.INCOME) in intents, "$intents")
    }

    @Test
    fun enterOnTheDescriptionSubmitsTheText() = phoneUiTest {
        typeInTheDescription(state)

        assertEquals<Intent<TransactionEditIntentReceiver>>(
            TransactionEditIntent.SubmitDescription("Padaria"),
            intents.last(),
        )
    }

    @Test
    fun enterOnTheDescriptionDoesNothingWhileSaving() = phoneUiTest {
        typeInTheDescription(state.copy(formStatus = FormStatus().startSaving()))

        assertTrue(intents.none { it is TransactionEditIntent.SubmitDescription }, "$intents")
    }

    @Test
    fun enterOnTheDescriptionDoesNotSaveOnAMediumWindow() = phoneUiTest {
        typeInTheDescription(state, WindowWidthClass.Medium)

        assertTrue(intents.none { it is TransactionEditIntent.SubmitDescription }, "$intents")
        assertTrue(TransactionEditIntent.Save !in intents, "$intents")
    }

    @Test
    fun todayOffersThePaidCheck() = phoneUiTest {
        show(state)

        awaitNode(hasText(getString(Res.string.tx_settled_expense)))
    }

    @Test
    fun aFutureDateHasNoPaidCheck() = phoneUiTest {
        val paid = getString(Res.string.tx_settled_expense)
        show(state.copy(form = state.form.copy(date = LocalDate(2026, 12, 27))))
        awaitNode(hasContentDescription(getString(Res.string.tx_repeat_never), substring = true))

        onNodeWithText(paid).assertDoesNotExist()
    }

    @Test
    fun paymentAndRepetitionShareARowWithTheirWholeText() = phoneUiTest {
        show(state)

        assertSideBySide(getString(Res.string.tx_settled_expense), getString(Res.string.tx_repeat_never))
    }

    @Test
    fun theLongestInstallmentTextStillSharesTheRow() = phoneUiTest {
        show(longestInstallment)

        assertSideBySide(getString(Res.string.tx_settled_first_installment), "99×")
    }

    @Test
    fun paymentAndRepetitionShareARowWithLargeText() = phoneUiTest(fontScale = 1.5f) {
        show(longestInstallment)

        assertSideBySide(getString(Res.string.tx_settled_first_installment), "99×")
    }

    @Test
    fun theAccountStaysAboveTheDateWithItsWholeName() = phoneUiTest { assertAccountAboveTheDate() }

    @Test
    fun theAccountStaysAboveTheDateWithItsWholeNameInLargeText() = phoneUiTest(fontScale = 2f) {
        assertAccountAboveTheDate()
    }

    @Test
    fun aCategoryNameOfTwoShortWordsStaysOnOneLine() = phoneUiTest {
        show(state.copy(categories = state.categories + CategoryOption("4", LONG_CATEGORY_NAME, CategoryFlow.EXPENSE)))
        val oneLine = onNodeWithText("Zoo", useUnmergedTree = true).fetchSemanticsNode().size.height

        val name = onNodeWithText(LONG_CATEGORY_NAME, useUnmergedTree = true)

        assertEquals(oneLine, name.fetchSemanticsNode().size.height)
        name.assertWhole()
    }

    @Test
    fun changingTheDayDoesNotMoveTheDate() = phoneUiTest(fontScale = 1.3f) {
        var shown by mutableStateOf(withAccount)
        setThemedContent { TransactionEditScreen(uiState = shown, onExecuteIntent = { }) }
        val today = getString(Res.string.tx_date_today)
        val tomorrow = getString(Res.string.tx_date_tomorrow)
        awaitNode(hasContentDescription(today, substring = true))
        val before = onNodeWithContentDescription(today, substring = true).fetchSemanticsNode().boundsInRoot

        shown = withAccount.copy(form = withAccount.form.copy(date = LocalDate(2026, 12, 25)))
        awaitNode(hasContentDescription(tomorrow, substring = true))

        val after = onNodeWithContentDescription(tomorrow, substring = true).fetchSemanticsNode().boundsInRoot
        assertEquals(before, after)
    }

    @Test
    fun aFutureDateLeavesTheWholeRowToTheRepetition() = phoneUiTest {
        show(state.copy(form = state.form.copy(date = LocalDate(2026, 12, 27))))
        val never = getString(Res.string.tx_repeat_never)
        awaitNode(hasContentDescription(never, substring = true))
        val repeat = onNodeWithContentDescription(never, substring = true)

        assertTrue(repeat.fetchSemanticsNode().boundsInRoot.width > PHONE_WIDTH * FULL_ROW_SHARE)
        repeat.assertWhole()
    }

    private suspend fun SkikoComposeUiTest.assertAccountAboveTheDate() {
        var shown by mutableStateOf(withAccount)
        setThemedContent { TransactionEditScreen(uiState = shown, onExecuteIntent = { }) }
        val today = getString(Res.string.tx_date_today)
        accountNames.forEach { name ->
            shown = withAccount.copy(accounts = withAccount.accounts.map { it.copy(name = name) })
            awaitNode(hasContentDescription(name, substring = true))
            val account = onNodeWithContentDescription(name, substring = true).fetchSemanticsNode().boundsInRoot
            val date = onNodeWithContentDescription(today, substring = true).fetchSemanticsNode().boundsInRoot

            assertTrue(account.bottom <= date.top, "$account $date")
            onNodeWithText(name, useUnmergedTree = true).assertWhole()
        }
    }

    private suspend fun SkikoComposeUiTest.assertSideBySide(payment: String, repetition: String) {
        awaitNode(hasText(payment))
        awaitNode(hasContentDescription(repetition, substring = true))
        val check = onNodeWithText(payment)
        val repeat = onNodeWithContentDescription(repetition, substring = true)
        val checkBounds = check.fetchSemanticsNode().boundsInRoot
        val repeatBounds = repeat.fetchSemanticsNode().boundsInRoot

        assertTrue(checkBounds.right <= repeatBounds.left, "$checkBounds $repeatBounds")
        assertTrue(checkBounds.center.y in repeatBounds.top..repeatBounds.bottom, "$checkBounds $repeatBounds")
        check.assertWhole()
        onNodeWithText(payment, useUnmergedTree = true).assertWhole()
        onNodeWithText(repetition, substring = true, useUnmergedTree = true).assertWhole()
        repeat.assertWhole()
    }

    private suspend fun SkikoComposeUiTest.show(uiState: TransactionEditUiState) {
        setThemedContent { TransactionEditScreen(uiState = uiState, onExecuteIntent = { intents += it }) }
        uiState.categoryTiles.forEach { awaitNode(hasText(it.name)) }
    }

    private suspend fun SkikoComposeUiTest.typeInTheDescription(
        shown: TransactionEditUiState,
        widthClass: WindowWidthClass = WindowWidthClass.Expanded,
    ) {
        val label = getString(Res.string.tx_description)
        setThemedContent {
            CompositionLocalProvider(LocalWindowWidthClass provides widthClass) {
                TransactionEditScreen(uiState = shown, onExecuteIntent = { intents += it })
            }
        }
        val description = hasSetTextAction() and hasContentDescription(label)
        awaitNode(description)
        onNode(description).performTextInput("Padaria")
        if (widthClass == WindowWidthClass.Expanded) {
            onNode(description).performImeAction()
        } else {
            onNode(description).assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Default))
        }
        waitForIdle()
    }
}
