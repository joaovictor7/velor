package app.velor.core.router.navkey.settings

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object SettingsNavKey : NavKey

@Serializable
data object ExportDataNavKey : NavKey

@Serializable
data object ImportDataNavKey : NavKey

@Serializable
data object SyncNavKey : NavKey
