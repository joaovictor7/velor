package app.velor.core.designsystem.component.list

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_entry_unsent
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import org.jetbrains.compose.resources.getString
import kotlin.test.Test

private const val NAME = "Alimentação"

@OptIn(ExperimentalTestApi::class)
class ListRowUiTest {

    @Test
    fun theButtonSaysItsNameAndThatItIsUnsent() = phoneUiTest {
        setThemedContent { ListRow(title = NAME, unsent = true, onClick = { }) }
        val state = getString(Res.string.ledger_entry_unsent)
        val button = hasClickAction() and hasText(NAME)
        awaitNode(button and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state))
    }

    @Test
    fun theButtonOfASentRowHasNoState() = phoneUiTest {
        setThemedContent { ListRow(title = NAME, onClick = { }) }
        val button = hasClickAction() and hasText(NAME)
        awaitNode(button)

        onNode(button).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun anUnreadRowSaysItIsUnread() = phoneUiTest {
        setThemedContent { ListRow(title = NAME, attention = true, attentionDescription = "unread", onClick = { }) }
        val button = hasClickAction() and hasText(NAME)

        awaitNode(button and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "unread"))
    }

    @Test
    fun aReadRowDoesNotSayItEvenWithTheDescription() = phoneUiTest {
        setThemedContent { ListRow(title = NAME, attention = false, attentionDescription = "unread", onClick = { }) }
        val button = hasClickAction() and hasText(NAME)
        awaitNode(button)

        onNode(button).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }
}
