package app.velor.core.ui.notification

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private class IosNotificationPermission : NotificationPermission {

    private val center = UNUserNotificationCenter.currentNotificationCenter()

    override var status by mutableStateOf<NotificationPermissionStatus?>(null)
        private set

    fun refresh() {
        center.getNotificationSettingsWithCompletionHandler { settings ->
            val read = when (settings?.authorizationStatus) {
                UNAuthorizationStatusNotDetermined -> NotificationPermissionStatus.NOT_REQUESTED
                UNAuthorizationStatusDenied -> NotificationPermissionStatus.DENIED
                else -> NotificationPermissionStatus.GRANTED
            }
            dispatch_async(dispatch_get_main_queue()) { status = read }
        }
    }

    override fun request() {
        if (status != NotificationPermissionStatus.NOT_REQUESTED) {
            openSettings()
            return
        }
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        center.requestAuthorizationWithOptions(options) { _, _ -> refresh() }
    }

    override fun openSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}

@Composable
actual fun rememberNotificationPermission(): NotificationPermission {
    val permission = remember { IosNotificationPermission() }
    LifecycleResumeEffect(permission) {
        permission.refresh()
        onPauseOrDispose {}
    }
    return permission
}
