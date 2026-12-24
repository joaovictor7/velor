package app.velor.feature.transactions.presentation.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.setThemedContent
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.resources.flow_income
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.feature.transactions.presentation.ui.edit.TransactionEditScreen
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.CategoryOption
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryForm
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryRepeat
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryStatus
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.core.ui.interfaces.Intent
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import app.velor.core.designsystem.resources.Res as DesignSystemRes

@OptIn(ExperimentalTestApi::class)
class TransactionEditScreenUiTest {
    private val intents = mutableListOf<Intent<TransactionEditIntentReceiver>>()

    private val state = TransactionEditUiState(
        status = EntryStatus.Ready,
        today = LocalDate(2026, 12, 24),
        form = EntryForm(date = LocalDate(2026, 12, 24)),
        categories = listOf("Zoo", "Alfa", "Mu").map { CategoryOption(it, it, CategoryFlow.EXPENSE) },
        keypadVisible = false,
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
        val smaller = formatMoney(3_333, "BRL")
        val larger = formatMoney(3_334, "BRL")

        awaitNode(hasContentDescription(larger, substring = true))
        onNodeWithContentDescription(larger, substring = true)
            .assertContentDescriptionContains(smaller, substring = true)
        assertContains(smaller, "33,33")
        assertContains(larger, "33,34")
    }

    @Test
    fun tappingAnotherTypeAsksForIt() = phoneUiTest {
        show(state)
        val income = getString(DesignSystemRes.string.flow_income)
        waitForIdle()

        awaitNode(hasText(income))
        onNodeWithText(income).performClick()

        assertTrue(TransactionEditIntent.SetType(TransactionType.INCOME) in intents, "$intents")
    }

    private suspend fun SkikoComposeUiTest.show(uiState: TransactionEditUiState) {
        setThemedContent { TransactionEditScreen(uiState = uiState, onExecuteIntent = { intents += it }) }
        uiState.categoryTiles.forEach { awaitNode(hasText(it.name)) }
    }
}
