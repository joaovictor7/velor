package app.velor.feature.root.navigation

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.RootTabSlot
import kotlinx.serialization.Serializable

@Serializable
internal data class RootPlaceholderNavKey(val slot: RootTabSlot) : NavKey
