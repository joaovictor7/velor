package app.velor.feature.categories.presentation.ui.tags.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface TagsIntentReceiver : IntentReceiver<TagsIntentReceiver> {
    fun retry()
    fun newTag()
    fun openTag(tagId: String)
}
