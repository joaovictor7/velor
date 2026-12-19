package app.velor.core.router.model

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.RootTabSlot

data class RootTab(
    val slot: RootTabSlot,
    val navKey: NavKey,
)
