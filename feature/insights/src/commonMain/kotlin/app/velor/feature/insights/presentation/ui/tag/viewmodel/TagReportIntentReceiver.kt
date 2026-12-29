package app.velor.feature.insights.presentation.ui.tag.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface TagReportIntentReceiver : IntentReceiver<TagReportIntentReceiver> {
    fun retry()
    fun edit()
    fun openEntry(id: String)
}
