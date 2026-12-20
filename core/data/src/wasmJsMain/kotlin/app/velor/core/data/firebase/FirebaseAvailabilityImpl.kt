package app.velor.core.data.firebase

import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.domain.config.WebFirebaseConfig
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.FirebaseOptions
import dev.gitlive.firebase.initialize

internal class FirebaseAvailabilityImpl : FirebaseAvailability {

    override val isAvailable by lazy {
        webFirebaseOptions()?.let { options ->
            runCatching { Firebase.initialize(options = options) }.isSuccess
        } ?: false
    }
}

internal fun webFirebaseOptions(): FirebaseOptions? {
    val apiKey = WebFirebaseConfig.API_KEY ?: return null
    val applicationId = WebFirebaseConfig.APPLICATION_ID ?: return null
    return FirebaseOptions(
        applicationId = applicationId,
        apiKey = apiKey,
        projectId = WebFirebaseConfig.PROJECT_ID,
        gaTrackingId = WebFirebaseConfig.MEASUREMENT_ID,
    )
}
