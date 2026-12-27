package app.velor.feature.insights.presentation.ui.category.viewmodel

import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.ui.interfaces.IntentReceiver

internal interface CategoryInsightIntentReceiver : IntentReceiver<CategoryInsightIntentReceiver> {
    fun show(key: CategoryInsightNavKey)
    fun retry()
    fun entryAnimationShown()
    fun edit()
    fun openEntry(id: String)
}
