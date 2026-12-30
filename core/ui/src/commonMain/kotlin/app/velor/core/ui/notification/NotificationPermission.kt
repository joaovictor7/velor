package app.velor.core.ui.notification

import androidx.compose.runtime.Composable

enum class NotificationPermissionStatus { GRANTED, NOT_REQUESTED, DENIED, UNSUPPORTED }

interface NotificationPermission {
    val status: NotificationPermissionStatus?

    fun request()

    fun openSettings()
}

@Composable
expect fun rememberNotificationPermission(): NotificationPermission
