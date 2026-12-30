package app.velor.core.router.navkey.settings

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.navkey.OngoingWorkNavKey
import kotlinx.serialization.Serializable

@Serializable
data object SettingsNavKey : NavKey

@Serializable
data object ExportDataNavKey : NavKey

@Serializable
data object ImportDataNavKey : OngoingWorkNavKey

@Serializable
data object SyncNavKey : NavKey

@Serializable
data object NotificationSettingsNavKey : NavKey
