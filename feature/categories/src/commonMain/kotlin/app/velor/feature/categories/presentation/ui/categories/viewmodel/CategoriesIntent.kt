package app.velor.feature.categories.presentation.ui.categories.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.ui.interfaces.Intent

internal sealed interface CategoriesIntent : Intent<CategoriesIntentReceiver> {
    data object Retry : CategoriesIntent {
        override fun execute(intentReceiver: CategoriesIntentReceiver) = intentReceiver.retry()
    }

    data class SelectFlow(private val flow: CategoryFlow) : CategoriesIntent {
        override fun execute(intentReceiver: CategoriesIntentReceiver) = intentReceiver.selectFlow(flow)
    }

    data object NewCategory : CategoriesIntent {
        override fun execute(intentReceiver: CategoriesIntentReceiver) = intentReceiver.newCategory()
    }

    data class OpenCategory(private val categoryId: String) : CategoriesIntent {
        override fun execute(intentReceiver: CategoriesIntentReceiver) = intentReceiver.openCategory(categoryId)
    }
}
