package app.velor.core.domain.enums

enum class Flavor {
    DEVELOP, PRODUCTION;

    override fun toString() = name.lowercase()

    companion object {
        fun String.getFlavor() = entries.find { it.toString() == this } ?: PRODUCTION
    }
}