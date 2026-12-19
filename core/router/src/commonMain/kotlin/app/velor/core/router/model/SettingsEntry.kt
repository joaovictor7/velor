package app.velor.core.router.model

import androidx.navigation3.runtime.NavKey
import org.jetbrains.compose.resources.StringResource

data class SettingsEntry(
    val title: StringResource,
    val navKey: NavKey,
    val order: Int,
)
