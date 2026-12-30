package app.velor.feature.home.presentation.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import app.velor.core.designsystem.composition.PrivacyProvider
import app.velor.core.domain.finance.model.AlertDay
import app.velor.core.domain.finance.model.AlertEntry
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.feature.home.presentation.ui.home.HomeScreen
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeStatus
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeUiState
import app.velor.feature.home.presentation.ui.notifications.NotificationsScreen
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsIntent
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsStatus
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsUiState
import app.velor.feature.home.resources.Res
import app.velor.feature.home.resources.notifications_empty_title
import app.velor.feature.home.resources.notifications_error_title
import app.velor.feature.home.resources.notifications_paid
import app.velor.feature.home.resources.notifications_title
import app.velor.feature.home.resources.notifications_unread
import app.velor.feature.home.resources.notifications_unread_row
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

private val today = LocalDate(2026, 6, 15)

@OptIn(ExperimentalTestApi::class)
class NotificationsUiTest {

    private fun entry(id: String, name: String, amount: Long?, settled: Boolean) = AlertEntry(
        AlertItem(id, AlertType.OVERDUE_PAYMENT, id, name, amount, "BRL", LocalDate(2026, 6, 14), null, settled),
        read = false,
    )

    private fun ready(vararg entries: AlertEntry, unread: Set<String> = emptySet()) = NotificationsUiState(
        status = NotificationsStatus.Ready,
        today = today,
        days = if (entries.isEmpty()) emptyList() else listOf(AlertDay(today, entries.toList())),
        unreadIds = unread,
    )

    private fun bell(unread: Int) = HomeUiState(
        status = HomeStatus.Ready,
        today = today,
        hasAccounts = true,
        alertsSupported = true,
        unreadAlerts = unread,
    )

    @Test
    fun theBellWithoutUnreadAlertsSaysOnlyItsName() = phoneUiTest {
        setThemedContent { HomeScreen(uiState = bell(0)) }

        awaitNode(hasContentDescription(getString(Res.string.notifications_title)))
    }

    @Test
    fun theBellSaysHowManyAlertsAreUnread() {
        listOf(1, 7).forEach { count ->
            phoneUiTest {
                setThemedContent { HomeScreen(uiState = bell(count)) }

                awaitNode(hasContentDescription(getPluralString(Res.plurals.notifications_unread, count, count)))
            }
        }
    }

    @Test
    fun theEmptyAreaSaysSo() = phoneUiTest {
        setThemedContent { NotificationsScreen(uiState = ready()) }

        awaitNode(hasText(getString(Res.string.notifications_empty_title)))
    }

    @Test
    fun theFailedAreaSaysSoAndRetries() = phoneUiTest {
        val intents = mutableListOf<Any>()
        setThemedContent {
            NotificationsScreen(
                uiState = NotificationsUiState(status = NotificationsStatus.Error),
                onExecuteIntent = { intents += it },
            )
        }
        awaitNode(hasText(getString(Res.string.notifications_error_title)))

        onAllNodes(hasClickAction())[onAllNodes(hasClickAction()).fetchSemanticsNodes().lastIndex].performClick()

        assertEquals(listOf<Any>(NotificationsIntent.VisibilityChanged(true), NotificationsIntent.Retry), intents)
    }

    @Test
    fun aPaidLineSaysItIsPaidAndAnUnreadOneThatItIsUnread() = phoneUiTest {
        setThemedContent {
            NotificationsScreen(
                uiState = ready(
                    entry("a", "Aluguel", -14_235, settled = true),
                    entry("b", "Internet", -5_000, settled = false),
                    unread = setOf("b"),
                ),
            )
        }
        val paid = getString(Res.string.notifications_paid)
        val unread = SemanticsMatcher.expectValue(
            SemanticsProperties.StateDescription,
            getString(Res.string.notifications_unread_row),
        )

        awaitNode(hasText("Aluguel") and hasText(paid, substring = true) and hasText("142", substring = true))
        awaitNode(hasText("Internet") and unread)
        assertEquals(1, onAllNodes(unread).fetchSemanticsNodes().size)
        assertEquals(1, onAllNodes(hasText(paid, substring = true)).fetchSemanticsNodes().size)
    }

    @Test
    fun aLineWithoutAmountAsItComesWhenValuesAreHiddenShowsNoValue() = phoneUiTest {
        setThemedContent {
            PrivacyProvider(hidden = true) {
                NotificationsScreen(uiState = ready(entry("a", "Aluguel", amount = null, settled = false)))
            }
        }

        awaitNode(hasText("Aluguel"))

        assertEquals(0, onAllNodes(hasText("R$", substring = true)).fetchSemanticsNodes().size)
    }
}
