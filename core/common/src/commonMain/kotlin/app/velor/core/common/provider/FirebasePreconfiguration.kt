package app.velor.core.common.provider

/** Setup that must run before the Firebase app is configured; it may not call any API of a configured app. */
fun interface FirebasePreconfiguration {
    fun apply()
}
