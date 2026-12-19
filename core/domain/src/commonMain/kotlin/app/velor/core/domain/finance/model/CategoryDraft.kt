package app.velor.core.domain.finance.model

data class CategoryDraft(
    val id: String? = null,
    val name: String,
    val sigla: String,
    val flow: CategoryFlow,
    val creating: Boolean = id == null,
)
