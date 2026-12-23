package app.velor.core.designsystem.component.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.matcher.any
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavActionMenuStateTest {

    /** A menu above the button, with two options of 100 x 50 stacked from its top. */
    private fun openByHolding(): NavActionMenuState {
        val first = attached()
        val second = attached()
        val menu = attached()
        every { menu.localBoundingBoxOf(first, any()) } returns Rect(0f, 0f, 100f, 50f)
        every { menu.localBoundingBoxOf(second, any()) } returns Rect(0f, 50f, 100f, 100f)
        return NavActionMenuState().apply {
            hold()
            offsetFromButton = IntOffset(0, -100)
            menuCoordinates = menu
            placeOption(0, first)
            placeOption(1, second)
        }
    }

    private fun attached() = mock<LayoutCoordinates> { every { isAttached } returns true }

    @Test
    fun `GIVEN a closed menu WHEN toggling twice THEN it opens and closes without being held`() {
        val state = NavActionMenuState()

        state.toggle()
        assertTrue(state.visible)
        assertFalse(state.held)

        state.toggle()
        assertFalse(state.visible)
    }

    @Test
    fun `GIVEN a held menu WHEN sliding to an option and releasing THEN that option is chosen and the menu closes`() {
        val state = openByHolding()

        state.slideTo(Offset(10f, -25f))
        assertEquals(1, state.highlighted)

        assertEquals(1, state.release())
        assertFalse(state.visible)
        assertFalse(state.held)
        assertNull(state.highlighted)
    }

    @Test
    fun `GIVEN a held menu WHEN releasing outside the options THEN nothing is chosen and the menu stays open`() {
        val state = openByHolding()

        state.slideTo(Offset(10f, -75f))
        assertEquals(0, state.highlighted)
        state.slideTo(Offset(10f, 20f))

        assertNull(state.release())
        assertTrue(state.visible)
        assertFalse(state.held)
    }

    @Test
    fun `GIVEN the menu not placed yet WHEN sliding THEN no option is highlighted`() {
        val state = NavActionMenuState().apply { hold() }

        state.slideTo(Offset.Zero)

        assertNull(state.highlighted)
        assertNull(state.release())
    }
}
