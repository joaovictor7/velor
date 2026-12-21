package app.velor.core.data.background

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

data class BackgroundWorkRequest(
    val id: String,
    val workerKey: String,
    val trigger: BackgroundTrigger,
    val constraints: BackgroundConstraints = BackgroundConstraints(),
    val policy: BackgroundWorkPolicy = BackgroundWorkPolicy.KEEP,
    val input: Map<String, String> = emptyMap(),
)

sealed interface BackgroundTrigger {
    data class OneTime(val delay: Duration = Duration.ZERO) : BackgroundTrigger

    data class Periodic(val interval: Duration, val initialDelay: Duration = Duration.ZERO) : BackgroundTrigger {
        init {
            require(interval >= MIN_INTERVAL) { "Periodic interval must be at least $MIN_INTERVAL" }
        }

        companion object {
            val MIN_INTERVAL: Duration = 15.minutes
        }
    }
}

data class BackgroundConstraints(
    val requiresNetwork: Boolean = false,
    val requiresCharging: Boolean = false,
)

enum class BackgroundWorkPolicy {
    KEEP,
    REPLACE,
}

enum class ScheduleResult {
    ACCEPTED,
    REJECTED,
    THROTTLED,
    UNSUPPORTED,
}
