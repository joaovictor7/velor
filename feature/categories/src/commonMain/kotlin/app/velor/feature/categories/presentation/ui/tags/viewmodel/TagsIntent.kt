package app.velor.feature.categories.presentation.ui.tags.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface TagsIntent : Intent<TagsIntentReceiver> {
    data object Retry : TagsIntent {
        override fun execute(intentReceiver: TagsIntentReceiver) = intentReceiver.retry()
    }

    data object NewTag : TagsIntent {
        override fun execute(intentReceiver: TagsIntentReceiver) = intentReceiver.newTag()
    }

    data class OpenTag(private val tagId: String) : TagsIntent {
        override fun execute(intentReceiver: TagsIntentReceiver) = intentReceiver.openTag(tagId)
    }
}
