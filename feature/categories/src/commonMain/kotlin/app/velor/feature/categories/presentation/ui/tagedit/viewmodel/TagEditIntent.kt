package app.velor.feature.categories.presentation.ui.tagedit.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface TagEditIntent : Intent<TagEditIntentReceiver> {
    data class SetName(private val value: String) : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.setName(value)

        override fun toString() = "SetName"
    }

    data object Save : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.save()
    }

    data object Retry : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.retry()
    }

    data object RequestClose : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.requestClose()
    }

    data object KeepEditing : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.keepEditing()
    }

    data object Discard : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.discard()
    }

    data object RequestDelete : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.requestDelete()
    }

    data object DismissDelete : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.dismissDelete()
    }

    data object ConfirmDelete : TagEditIntent {
        override fun execute(intentReceiver: TagEditIntentReceiver) = intentReceiver.confirmDelete()
    }
}
