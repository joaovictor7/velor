package app.velor.feature.login.presentation.util

private const val SECONDS_PER_MINUTE = 60

internal fun formatCountdown(totalSeconds: Int): String {
    val seconds = (totalSeconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')
    return "${totalSeconds / SECONDS_PER_MINUTE}:$seconds"
}
