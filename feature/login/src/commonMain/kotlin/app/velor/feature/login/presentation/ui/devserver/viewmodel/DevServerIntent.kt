package app.velor.feature.login.presentation.ui.devserver.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface DevServerIntent : Intent<DevServerIntentReceiver> {
    data class Test(private val url: String) : DevServerIntent {
        override fun execute(intentReceiver: DevServerIntentReceiver) {
            intentReceiver.test(url)
        }
    }

    data class Save(private val url: String) : DevServerIntent {
        override fun execute(intentReceiver: DevServerIntentReceiver) {
            intentReceiver.save(url)
        }
    }

    data object RestoreDefault : DevServerIntent {
        override fun execute(intentReceiver: DevServerIntentReceiver) {
            intentReceiver.restoreDefault()
        }
    }
}
