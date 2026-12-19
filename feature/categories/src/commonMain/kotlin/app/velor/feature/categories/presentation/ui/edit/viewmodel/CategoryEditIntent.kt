package app.velor.feature.categories.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.ui.interfaces.Intent

internal sealed interface CategoryEditIntent : Intent<CategoryEditIntentReceiver> {
    data class SetName(private val value: String) : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.setName(value)

        override fun toString() = "SetName"
    }

    data class SetIcon(private val icon: CategoryIcon) : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.setIcon(icon)
    }

    data class SetFlow(private val flow: CategoryFlow) : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.setFlow(flow)
    }

    data object Save : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.save()
    }

    data object Retry : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.retry()
    }

    data object RequestClose : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.requestClose()
    }

    data object KeepEditing : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.keepEditing()
    }

    data object Discard : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.discard()
    }

    data object RequestDelete : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.requestDelete()
    }

    data object DismissDelete : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.dismissDelete()
    }

    data object ConfirmDelete : CategoryEditIntent {
        override fun execute(intentReceiver: CategoryEditIntentReceiver) = intentReceiver.confirmDelete()
    }
}
