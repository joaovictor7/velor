package app.velor.feature.categories.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.ui.interfaces.IntentReceiver

internal interface CategoryEditIntentReceiver : IntentReceiver<CategoryEditIntentReceiver> {
    fun setName(value: String)
    fun setIcon(icon: CategoryIcon)
    fun setFlow(flow: CategoryFlow)
    fun save()
    fun retry()
    fun requestClose()
    fun keepEditing()
    fun discard()
    fun requestDelete()
    fun dismissDelete()
    fun confirmDelete()
}
