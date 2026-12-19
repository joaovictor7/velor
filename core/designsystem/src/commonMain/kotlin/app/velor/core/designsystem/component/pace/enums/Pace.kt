package app.velor.core.designsystem.component.pace.enums

enum class Pace {
    Calm,
    Attention,
    Tight;

    companion object {
        /** Calm when the free amount per day covers the average daily spend, Attention from half of it, else Tight. */
        fun of(freePerDay: Long, averagePerDay: Long): Pace = when {
            averagePerDay <= 0L || freePerDay >= averagePerDay -> Calm
            freePerDay * 2 >= averagePerDay -> Attention
            else -> Tight
        }
    }
}
