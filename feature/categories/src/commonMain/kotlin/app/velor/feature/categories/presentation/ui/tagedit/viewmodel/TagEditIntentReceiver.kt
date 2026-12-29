package app.velor.feature.categories.presentation.ui.tagedit.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface TagEditIntentReceiver : IntentReceiver<TagEditIntentReceiver> {
    fun setName(value: String)
    fun save()
    fun retry()
    fun requestClose()
    fun keepEditing()
    fun discard()
    fun requestDelete()
    fun dismissDelete()
    fun confirmDelete()
}
