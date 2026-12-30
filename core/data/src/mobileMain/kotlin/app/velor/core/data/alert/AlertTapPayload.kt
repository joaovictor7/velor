package app.velor.core.data.alert

import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertTap
import app.velor.core.domain.finance.model.AlertType
import kotlinx.datetime.LocalDate

internal const val ALERT_USER_KEY = "velor_alert_user"
internal const val ALERT_TYPE_KEY = "velor_alert_type"
internal const val ALERT_DAY_KEY = "velor_alert_day"
internal const val ALERT_TARGETS_KEY = "velor_alert_targets"
private const val TARGET_SEPARATOR = ","

internal val AlertGroup.alertKey get() = "${type.name}:$day"

internal fun AlertGroup.tapPayload(userId: String): Map<String, String> = mapOf(
    ALERT_USER_KEY to userId,
    ALERT_TYPE_KEY to type.name,
    ALERT_DAY_KEY to day.toString(),
    ALERT_TARGETS_KEY to items.joinToString(TARGET_SEPARATOR) { it.targetId },
)

internal fun alertTapOf(read: (String) -> String?): AlertTap? {
    val userId = read(ALERT_USER_KEY) ?: return null
    val type = AlertType.entries.firstOrNull { it.name == read(ALERT_TYPE_KEY) } ?: return null
    val day = read(ALERT_DAY_KEY)?.let(::dayOf) ?: return null
    val targets = read(ALERT_TARGETS_KEY)?.split(TARGET_SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
    return if (targets.isEmpty()) null else AlertTap(userId, type, day, targets)
}

private fun dayOf(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (_: IllegalArgumentException) {
    null
}
