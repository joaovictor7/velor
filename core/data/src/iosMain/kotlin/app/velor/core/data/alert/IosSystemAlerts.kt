package app.velor.core.data.alert

import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

private const val MAX_PENDING = 64

internal class IosSystemAlerts : SystemAlerts {

    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    override fun replace(upcoming: List<PreparedAlert>, due: List<PreparedAlert>) {
        val now = Clock.System.now()
        val requests = upcoming.filter { it.notifyAt > now }
            .sortedBy { it.notifyAt }
            .take(MAX_PENDING)
            .map(::request)
        center.removeAllPendingNotificationRequests()
        requests.forEach { center.addNotificationRequest(it, withCompletionHandler = null) }
    }

    override fun cancelAll() {
        center.removeAllPendingNotificationRequests()
        center.removeAllDeliveredNotifications()
    }

    private fun request(alert: PreparedAlert): UNNotificationRequest {
        val content = UNMutableNotificationContent()
        content.setTitle(alert.message.title)
        content.setBody(alert.message.body)
        content.setSound(UNNotificationSound.defaultSound())
        content.setUserInfo(alert.payload.entries.associate { it.key to it.value })
        val local = alert.notifyAt.toLocalDateTime(TimeZone.currentSystemDefault())
        val components = NSDateComponents()
        components.calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
        components.year = local.year.toLong()
        components.month = local.month.number.toLong()
        components.day = local.day.toLong()
        components.hour = local.hour.toLong()
        components.minute = local.minute.toLong()
        val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(components, repeats = false)
        return UNNotificationRequest.requestWithIdentifier(alert.key, content, trigger)
    }
}
