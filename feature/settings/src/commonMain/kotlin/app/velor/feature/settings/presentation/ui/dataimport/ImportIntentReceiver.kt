package app.velor.feature.settings.presentation.ui.dataimport

import app.velor.core.ui.file.PickResult
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.interfaces.IntentReceiver

internal interface ImportIntentReceiver : IntentReceiver<ImportIntentReceiver> {
    fun choose()
    fun picked(result: PickResult)
    fun confirm()
    fun retrySending()
}

internal sealed interface ImportIntent : Intent<ImportIntentReceiver> {
    data object Choose : ImportIntent {
        override fun execute(intentReceiver: ImportIntentReceiver) = intentReceiver.choose()
    }

    data class Picked(private val result: PickResult) : ImportIntent {
        override fun execute(intentReceiver: ImportIntentReceiver) = intentReceiver.picked(result)
    }

    data object Confirm : ImportIntent {
        override fun execute(intentReceiver: ImportIntentReceiver) = intentReceiver.confirm()
    }

    data object RetrySending : ImportIntent {
        override fun execute(intentReceiver: ImportIntentReceiver) = intentReceiver.retrySending()
    }
}
