package app.velor.core.domain.finance.model

data class TagDraft(
    val id: String? = null,
    val name: String,
    val creating: Boolean = id == null,
)
