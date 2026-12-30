package app.velor.core.data.alert

import kotlin.time.Instant

internal data class AlarmPlan(val armed: List<PreparedAlert>, val cancelled: Set<String>)

internal fun alarmPlan(
    upcoming: List<PreparedAlert>,
    due: List<PreparedAlert>,
    stored: Map<String, Int>,
    bootCount: Int,
    now: Instant,
): AlarmPlan {
    val armed = (due + upcoming)
        .associateBy { it.key }
        .filterValues { it.notifyAt > now || stored[it.key] == bootCount }
    return AlarmPlan(armed = armed.values.toList(), cancelled = stored.keys - armed.keys)
}
