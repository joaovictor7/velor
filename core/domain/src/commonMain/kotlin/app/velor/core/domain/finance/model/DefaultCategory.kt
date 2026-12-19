package app.velor.core.domain.finance.model

enum class DefaultCategory(val key: String, val flow: CategoryFlow, val sigla: String) {
    PAYMENTS("payments", CategoryFlow.EXPENSE, "PG"),
    HOUSING("housing", CategoryFlow.EXPENSE, "MO"),
    CAR("car", CategoryFlow.EXPENSE, "CA"),
    OTHER_EXPENSE("other_expense", CategoryFlow.EXPENSE, "OU"),
    GROCERIES("groceries", CategoryFlow.EXPENSE, "SU"),
    SUBSCRIPTIONS("subscriptions", CategoryFlow.EXPENSE, "AS"),
    FOOD("food", CategoryFlow.EXPENSE, "AL"),
    HEALTH("health", CategoryFlow.EXPENSE, "SD"),
    SALARY("salary", CategoryFlow.INCOME, "SL"),
    FREELANCE("freelance", CategoryFlow.INCOME, "FR"),
    REIMBURSEMENT("reimbursement", CategoryFlow.INCOME, "RB"),
    YIELDS("yields", CategoryFlow.INCOME, "RD"),
    OTHER_INCOME("other_income", CategoryFlow.INCOME, "OE"),
    ;

    companion object {
        fun fromKey(key: String?): DefaultCategory? = entries.firstOrNull { it.key == key }

        fun otherFor(flow: CategoryFlow): DefaultCategory = when (flow) {
            CategoryFlow.EXPENSE -> OTHER_EXPENSE
            CategoryFlow.INCOME -> OTHER_INCOME
        }
    }
}
