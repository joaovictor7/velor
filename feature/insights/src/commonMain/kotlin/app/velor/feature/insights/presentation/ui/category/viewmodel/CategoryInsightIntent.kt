package app.velor.feature.insights.presentation.ui.category.viewmodel

import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.ui.interfaces.Intent

internal sealed interface CategoryInsightIntent : Intent<CategoryInsightIntentReceiver> {
    data object Retry : CategoryInsightIntent {
        override fun execute(intentReceiver: CategoryInsightIntentReceiver) = intentReceiver.retry()
    }

    data object EntryAnimationShown : CategoryInsightIntent {
        override fun execute(intentReceiver: CategoryInsightIntentReceiver) = intentReceiver.entryAnimationShown()
    }

    data object Edit : CategoryInsightIntent {
        override fun execute(intentReceiver: CategoryInsightIntentReceiver) = intentReceiver.edit()
    }

    data class Show(private val key: CategoryInsightNavKey) : CategoryInsightIntent {
        override fun execute(intentReceiver: CategoryInsightIntentReceiver) = intentReceiver.show(key)
    }

    data class OpenEntry(private val id: String) : CategoryInsightIntent {
        override fun execute(intentReceiver: CategoryInsightIntentReceiver) = intentReceiver.openEntry(id)
    }
}
