package app.velor.core.designsystem.component.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toOffset

/** [held] is true while the finger that opened the menu is still down; [highlighted] is the option under it. */
@Stable
internal class NavActionMenuState {
    var visible by mutableStateOf(false)
        private set
    var held by mutableStateOf(false)
        private set
    var highlighted by mutableStateOf<Int?>(null)
        private set

    /** Where the menu is, counted from the top start of the button. */
    var offsetFromButton = IntOffset.Zero
    var menuCoordinates: LayoutCoordinates? = null
    private val optionCoordinates = mutableMapOf<Int, LayoutCoordinates>()

    fun toggle() {
        if (visible) dismiss() else visible = true
    }

    fun hold() {
        held = true
        visible = true
    }

    fun placeOption(index: Int, coordinates: LayoutCoordinates) {
        optionCoordinates[index] = coordinates
    }

    /** [position] is counted from the top start of the button. */
    fun slideTo(position: Offset) {
        val menu = menuCoordinates?.takeIf { it.isAttached } ?: return
        val inMenu = position - offsetFromButton.toOffset()
        highlighted = optionCoordinates.entries
            .firstOrNull { (_, option) -> option.isAttached && inMenu in menu.localBoundingBoxOf(option) }
            ?.key
    }

    /** Ends the slide and returns the chosen option; released outside the options, the menu stays open. */
    fun release(): Int? {
        val chosen = highlighted
        held = false
        highlighted = null
        if (chosen != null) dismiss()
        return chosen
    }

    fun dismiss() {
        visible = false
        held = false
        highlighted = null
        menuCoordinates = null
        optionCoordinates.clear()
    }
}

@Composable
internal fun rememberNavActionMenuState(): NavActionMenuState = remember { NavActionMenuState() }
