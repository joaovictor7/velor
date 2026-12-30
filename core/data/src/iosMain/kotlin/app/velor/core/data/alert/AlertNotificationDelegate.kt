package app.velor.core.data.alert

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.domain.finance.provider.AlertTapCenter
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ObjCSignatureOverride
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationDefaultActionIdentifier
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject

private class AlertNotificationDelegate(
    private val taps: AlertTapCenter,
) : NSObject(), UNUserNotificationCenterDelegateProtocol {

    @OptIn(BetaInteropApi::class)
    @ObjCSignatureOverride
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit,
    ) {
        withCompletionHandler(
            UNNotificationPresentationOptionBanner or
                UNNotificationPresentationOptionList or
                UNNotificationPresentationOptionSound,
        )
    }

    @OptIn(BetaInteropApi::class)
    @ObjCSignatureOverride
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit,
    ) {
        if (didReceiveNotificationResponse.actionIdentifier == UNNotificationDefaultActionIdentifier) {
            val userInfo = didReceiveNotificationResponse.notification.request.content.userInfo
            alertTapOf { userInfo[it] as? String }?.let(taps::open)
        }
        withCompletionHandler()
    }
}

internal class AlertNotificationApplicationRunner(
    taps: AlertTapCenter,
) : ApplicationRunner {
    private val delegate = AlertNotificationDelegate(taps)

    override fun onCreate() {
        UNUserNotificationCenter.currentNotificationCenter().delegate = delegate
    }
}
