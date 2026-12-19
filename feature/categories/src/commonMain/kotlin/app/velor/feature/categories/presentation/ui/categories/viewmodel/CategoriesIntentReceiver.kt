package app.velor.feature.categories.presentation.ui.categories.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.ui.interfaces.IntentReceiver

internal interface CategoriesIntentReceiver : IntentReceiver<CategoriesIntentReceiver> {
    fun retry()
    fun selectFlow(flow: CategoryFlow)
    fun newCategory()
    fun openCategory(categoryId: String)
}
