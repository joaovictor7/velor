package app.velor.feature.root.presentation.state

import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.feature.root.resources.Res
import app.velor.feature.root.resources.root_category_car
import app.velor.feature.root.resources.root_category_food
import app.velor.feature.root.resources.root_category_freelance
import app.velor.feature.root.resources.root_category_groceries
import app.velor.feature.root.resources.root_category_health
import app.velor.feature.root.resources.root_category_housing
import app.velor.feature.root.resources.root_category_other_expense
import app.velor.feature.root.resources.root_category_other_income
import app.velor.feature.root.resources.root_category_payments
import app.velor.feature.root.resources.root_category_reimbursement
import app.velor.feature.root.resources.root_category_salary
import app.velor.feature.root.resources.root_category_subscriptions
import app.velor.feature.root.resources.root_category_yields
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

internal fun interface DefaultCategoryNameProvider {
    suspend fun load(): Map<DefaultCategory, String>
}

internal class ResourceDefaultCategoryNameProvider : DefaultCategoryNameProvider {
    override suspend fun load(): Map<DefaultCategory, String> =
        DefaultCategory.entries.associateWith { getString(it.nameResource()) }
}

private fun DefaultCategory.nameResource(): StringResource = when (this) {
    DefaultCategory.PAYMENTS -> Res.string.root_category_payments
    DefaultCategory.HOUSING -> Res.string.root_category_housing
    DefaultCategory.CAR -> Res.string.root_category_car
    DefaultCategory.OTHER_EXPENSE -> Res.string.root_category_other_expense
    DefaultCategory.GROCERIES -> Res.string.root_category_groceries
    DefaultCategory.SUBSCRIPTIONS -> Res.string.root_category_subscriptions
    DefaultCategory.FOOD -> Res.string.root_category_food
    DefaultCategory.HEALTH -> Res.string.root_category_health
    DefaultCategory.SALARY -> Res.string.root_category_salary
    DefaultCategory.FREELANCE -> Res.string.root_category_freelance
    DefaultCategory.REIMBURSEMENT -> Res.string.root_category_reimbursement
    DefaultCategory.YIELDS -> Res.string.root_category_yields
    DefaultCategory.OTHER_INCOME -> Res.string.root_category_other_income
}
