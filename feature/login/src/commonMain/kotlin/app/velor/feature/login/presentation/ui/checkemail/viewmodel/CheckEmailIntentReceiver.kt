package app.velor.feature.login.presentation.ui.checkemail.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface CheckEmailIntentReceiver : IntentReceiver<CheckEmailIntentReceiver> {
    fun confirm()
    fun resend()
    fun useOtherEmail()
}
