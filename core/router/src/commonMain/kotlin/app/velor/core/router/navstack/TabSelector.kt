package app.velor.core.router.navstack

import androidx.compose.runtime.staticCompositionLocalOf
import app.velor.core.router.enums.RootTabSlot

/** Lets a tab screen switch to another tab of the shell. */
fun interface TabSelector {
    fun select(slot: RootTabSlot)
}

val LocalTabSelector = staticCompositionLocalOf { TabSelector { } }
