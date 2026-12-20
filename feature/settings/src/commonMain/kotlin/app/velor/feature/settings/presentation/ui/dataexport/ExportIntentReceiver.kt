package app.velor.feature.settings.presentation.ui.dataexport

import app.velor.core.ui.file.HandOffResult
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.interfaces.IntentReceiver

internal interface ExportIntentReceiver : IntentReceiver<ExportIntentReceiver> {
    fun generate()
    fun requestSave()
    fun requestShare()
    fun delivered(result: HandOffResult)
}

internal sealed interface ExportIntent : Intent<ExportIntentReceiver> {
    data object Generate : ExportIntent {
        override fun execute(intentReceiver: ExportIntentReceiver) = intentReceiver.generate()
    }

    data object Save : ExportIntent {
        override fun execute(intentReceiver: ExportIntentReceiver) = intentReceiver.requestSave()
    }

    data object Share : ExportIntent {
        override fun execute(intentReceiver: ExportIntentReceiver) = intentReceiver.requestShare()
    }

    data class Delivered(private val result: HandOffResult) : ExportIntent {
        override fun execute(intentReceiver: ExportIntentReceiver) = intentReceiver.delivered(result)
    }
}
