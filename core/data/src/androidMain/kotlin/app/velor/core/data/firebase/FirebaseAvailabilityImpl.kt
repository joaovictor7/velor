package app.velor.core.data.firebase

import android.content.Context
import app.velor.core.common.provider.FirebaseAvailability
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps

internal class FirebaseAvailabilityImpl(
    private val context: Context,
) : FirebaseAvailability {

    override val isAvailable by lazy {
        runCatching { Firebase.apps(context).isNotEmpty() }.getOrDefault(false)
    }
}
