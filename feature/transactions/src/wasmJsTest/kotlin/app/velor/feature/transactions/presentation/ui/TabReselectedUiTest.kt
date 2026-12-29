package app.velor.feature.transactions.presentation.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.navstack.LocalTabReselections
import app.velor.core.router.navstack.OnTabReselected
import app.velor.core.router.navstack.TabReselections
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val START = 1000
private const val ELSEWHERE = 500

@OptIn(ExperimentalTestApi::class)
class TabReselectedUiTest {

    @Test
    fun tapOnTheTabStillWorksAfterAnotherScrollInterruptsTheReturnToTheStart() = phoneUiTest {
        val reselections = TabReselections()
        val scrollState = ScrollState(initial = 0)
        lateinit var scope: CoroutineScope
        setThemedContent {
            scope = rememberCoroutineScope()
            CompositionLocalProvider(LocalTabReselections provides reselections) {
                OnTabReselected(RootTabSlot.HOME) { scrollState.animateScrollTo(0) }
                Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
                    Box(Modifier.fillMaxWidth().height(3000.dp))
                }
            }
        }
        runOnIdle { scope.launch { scrollState.scrollTo(START) } }
        waitForIdle()
        assertEquals(START, scrollState.value)

        mainClock.autoAdvance = false
        runOnIdle { reselections.emit(RootTabSlot.HOME) }
        mainClock.advanceTimeBy(100)
        assertTrue(scrollState.value in 1 until START, "not interrupted midway: ${scrollState.value}")

        runOnIdle { scope.launch { scrollState.scrollTo(ELSEWHERE) } }
        mainClock.advanceTimeBy(100)
        assertEquals(ELSEWHERE, scrollState.value)

        mainClock.autoAdvance = true
        runOnIdle { reselections.emit(RootTabSlot.HOME) }
        waitForIdle()
        assertEquals(0, scrollState.value)
    }
}
