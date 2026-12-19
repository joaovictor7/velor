package app.velor.core.common.extension

private const val SECONDS_PER_MINUTE = 60

val Int?.toIntOrZero get() = this ?: 0

fun formatCountdown(totalSeconds: Int): String {
    val seconds = (totalSeconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')
    return "${totalSeconds / SECONDS_PER_MINUTE}:$seconds"
}
