package app.velor.core.domain.finance.model

data class CategoryDraft(
    val id: String? = null,
    val name: String,
    val flow: CategoryFlow,
    val icon: String? = null,
    val creating: Boolean = id == null,
)
