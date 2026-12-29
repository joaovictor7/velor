package app.velor.feature.insights.presentation.ui.tag.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface TagReportIntent : Intent<TagReportIntentReceiver> {
    data object Retry : TagReportIntent {
        override fun execute(intentReceiver: TagReportIntentReceiver) = intentReceiver.retry()
    }

    data object Edit : TagReportIntent {
        override fun execute(intentReceiver: TagReportIntentReceiver) = intentReceiver.edit()
    }

    data class OpenEntry(private val id: String) : TagReportIntent {
        override fun execute(intentReceiver: TagReportIntentReceiver) = intentReceiver.openEntry(id)
    }
}
