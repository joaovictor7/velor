package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.rule.SeriesScope
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

private const val DRAFT_KEY = "entry_draft"

@Serializable
internal data class EntryDraft(
    val form: EntryForm,
    val initialForm: EntryForm,
    val statementChoice: Boolean? = null,
    val pendingCategoryId: String? = null,
    val touched: Set<QuickField> = emptySet(),
    val written: Set<QuickField> = emptySet(),
    val beforeQuickEntry: EntryForm? = null,
    val appliedDescription: String? = null,
    val scope: SeriesScope = SeriesScope.THIS_ONLY,
) {
    override fun toString() = "EntryDraft"
}

internal class EntryDraftStore(private val savedState: SavedStateHandle) {

    fun read(): EntryDraft? = savedState.get<String>(DRAFT_KEY)?.let { stored ->
        runCatching { Json.decodeFromString(EntryDraft.serializer(), stored) }.getOrNull()
    }

    fun keep(draft: EntryDraft) {
        savedState[DRAFT_KEY] = Json.encodeToString(EntryDraft.serializer(), draft)
    }

    fun clear() {
        savedState.remove<String>(DRAFT_KEY)
    }
}

@Serializable
private data class SavedAmount(
    val magnitudeCents: Long,
    val negative: Boolean,
    val prefilled: Boolean,
    val signChosen: Boolean,
)

internal object AmountInputSerializer : KSerializer<AmountInput> {
    private val saved = SavedAmount.serializer()

    override val descriptor = saved.descriptor

    override fun serialize(encoder: Encoder, value: AmountInput) = encoder.encodeSerializableValue(
        saved,
        SavedAmount(value.magnitudeCents, value.negative, value.prefilled, value.signChosen),
    )

    override fun deserialize(decoder: Decoder) = decoder.decodeSerializableValue(saved).let {
        AmountInput(it.magnitudeCents, it.negative, it.prefilled, it.signChosen)
    }
}
