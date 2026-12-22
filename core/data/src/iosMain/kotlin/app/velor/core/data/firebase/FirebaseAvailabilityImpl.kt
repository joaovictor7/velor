package app.velor.core.data.firebase

import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.common.provider.FirebasePreconfiguration
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.initialize
import platform.Foundation.NSBundle

/** Configures Firebase when created, so it must be created on the main thread at app startup. */
internal class FirebaseAvailabilityImpl(preconfiguration: FirebasePreconfiguration) : FirebaseAvailability {

    override val isAvailable: Boolean = configureIfPossible(preconfiguration)

    private fun configureIfPossible(preconfiguration: FirebasePreconfiguration): Boolean {
        preconfiguration.apply()
        if (Firebase.apps().isNotEmpty()) return true
        val hasConfigFile = NSBundle.mainBundle.pathForResource(CONFIG_FILE, ofType = CONFIG_EXTENSION) != null
        return hasConfigFile && runCatching { Firebase.initialize() }.isSuccess
    }

    private companion object {
        const val CONFIG_FILE = "GoogleService-Info"
        const val CONFIG_EXTENSION = "plist"
    }
}
