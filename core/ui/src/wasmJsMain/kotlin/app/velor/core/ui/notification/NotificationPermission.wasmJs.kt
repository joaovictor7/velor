package app.velor.core.ui.notification

import androidx.compose.runtime.Composable

private object UnsupportedNotificationPermission : NotificationPermission {
    override val status = NotificationPermissionStatus.UNSUPPORTED

    override fun request() = Unit

    override fun openSettings() = Unit
}

@Composable
actual fun rememberNotificationPermission(): NotificationPermission = UnsupportedNotificationPermission
