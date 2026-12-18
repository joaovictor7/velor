package app.velor.feature.login.presentation.ui.checkemail.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface CheckEmailIntent : Intent<CheckEmailIntentReceiver> {
    data object Confirm : CheckEmailIntent {
        override fun execute(intentReceiver: CheckEmailIntentReceiver) {
            intentReceiver.confirm()
        }
    }

    data object Resend : CheckEmailIntent {
        override fun execute(intentReceiver: CheckEmailIntentReceiver) {
            intentReceiver.resend()
        }
    }

    data object UseOtherEmail : CheckEmailIntent {
        override fun execute(intentReceiver: CheckEmailIntentReceiver) {
            intentReceiver.useOtherEmail()
        }
    }
}
