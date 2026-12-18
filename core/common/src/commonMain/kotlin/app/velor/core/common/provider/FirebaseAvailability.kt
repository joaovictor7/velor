package app.velor.core.common.provider

/** Whether the Firebase app of this platform is configured; when false, no Firebase API may be called. */
interface FirebaseAvailability {
    val isAvailable: Boolean
}
