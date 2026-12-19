package app.velor.core.designsystem.component.category

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.category_icon_bill
import app.velor.core.designsystem.resources.category_icon_car
import app.velor.core.designsystem.resources.category_icon_clothing
import app.velor.core.designsystem.resources.category_icon_coffee
import app.velor.core.designsystem.resources.category_icon_education
import app.velor.core.designsystem.resources.category_icon_energy
import app.velor.core.designsystem.resources.category_icon_fitness
import app.velor.core.designsystem.resources.category_icon_food
import app.velor.core.designsystem.resources.category_icon_gift
import app.velor.core.designsystem.resources.category_icon_groceries
import app.velor.core.designsystem.resources.category_icon_health
import app.velor.core.designsystem.resources.category_icon_home
import app.velor.core.designsystem.resources.category_icon_internet
import app.velor.core.designsystem.resources.category_icon_leisure
import app.velor.core.designsystem.resources.category_icon_other
import app.velor.core.designsystem.resources.category_icon_pet
import app.velor.core.designsystem.resources.category_icon_refund
import app.velor.core.designsystem.resources.category_icon_repair
import app.velor.core.designsystem.resources.category_icon_salary
import app.velor.core.designsystem.resources.category_icon_subscription
import app.velor.core.designsystem.resources.category_icon_tag
import app.velor.core.designsystem.resources.category_icon_travel
import app.velor.core.designsystem.resources.category_icon_work
import app.velor.core.designsystem.resources.category_icon_yield
import app.velor.core.designsystem.resources.ic_category_bill
import app.velor.core.designsystem.resources.ic_category_car
import app.velor.core.designsystem.resources.ic_category_clothing
import app.velor.core.designsystem.resources.ic_category_coffee
import app.velor.core.designsystem.resources.ic_category_education
import app.velor.core.designsystem.resources.ic_category_energy
import app.velor.core.designsystem.resources.ic_category_fitness
import app.velor.core.designsystem.resources.ic_category_food
import app.velor.core.designsystem.resources.ic_category_gift
import app.velor.core.designsystem.resources.ic_category_groceries
import app.velor.core.designsystem.resources.ic_category_health
import app.velor.core.designsystem.resources.ic_category_home
import app.velor.core.designsystem.resources.ic_category_internet
import app.velor.core.designsystem.resources.ic_category_leisure
import app.velor.core.designsystem.resources.ic_category_other
import app.velor.core.designsystem.resources.ic_category_pet
import app.velor.core.designsystem.resources.ic_category_refund
import app.velor.core.designsystem.resources.ic_category_repair
import app.velor.core.designsystem.resources.ic_category_salary
import app.velor.core.designsystem.resources.ic_category_subscription
import app.velor.core.designsystem.resources.ic_category_tag
import app.velor.core.designsystem.resources.ic_category_travel
import app.velor.core.designsystem.resources.ic_category_work
import app.velor.core.designsystem.resources.ic_category_yield
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

fun CategoryIcon.drawable(): DrawableResource = when (this) {
    CategoryIcon.BILL -> Res.drawable.ic_category_bill
    CategoryIcon.HOME -> Res.drawable.ic_category_home
    CategoryIcon.CAR -> Res.drawable.ic_category_car
    CategoryIcon.GROCERIES -> Res.drawable.ic_category_groceries
    CategoryIcon.SUBSCRIPTION -> Res.drawable.ic_category_subscription
    CategoryIcon.FOOD -> Res.drawable.ic_category_food
    CategoryIcon.COFFEE -> Res.drawable.ic_category_coffee
    CategoryIcon.HEALTH -> Res.drawable.ic_category_health
    CategoryIcon.FITNESS -> Res.drawable.ic_category_fitness
    CategoryIcon.EDUCATION -> Res.drawable.ic_category_education
    CategoryIcon.CLOTHING -> Res.drawable.ic_category_clothing
    CategoryIcon.GIFT -> Res.drawable.ic_category_gift
    CategoryIcon.PET -> Res.drawable.ic_category_pet
    CategoryIcon.TRAVEL -> Res.drawable.ic_category_travel
    CategoryIcon.LEISURE -> Res.drawable.ic_category_leisure
    CategoryIcon.INTERNET -> Res.drawable.ic_category_internet
    CategoryIcon.ENERGY -> Res.drawable.ic_category_energy
    CategoryIcon.REPAIR -> Res.drawable.ic_category_repair
    CategoryIcon.SALARY -> Res.drawable.ic_category_salary
    CategoryIcon.WORK -> Res.drawable.ic_category_work
    CategoryIcon.REFUND -> Res.drawable.ic_category_refund
    CategoryIcon.YIELD -> Res.drawable.ic_category_yield
    CategoryIcon.OTHER -> Res.drawable.ic_category_other
    CategoryIcon.TAG -> Res.drawable.ic_category_tag
}

@Composable
fun CategoryIcon.label(): String = stringResource(
    when (this) {
        CategoryIcon.BILL -> Res.string.category_icon_bill
        CategoryIcon.HOME -> Res.string.category_icon_home
        CategoryIcon.CAR -> Res.string.category_icon_car
        CategoryIcon.GROCERIES -> Res.string.category_icon_groceries
        CategoryIcon.SUBSCRIPTION -> Res.string.category_icon_subscription
        CategoryIcon.FOOD -> Res.string.category_icon_food
        CategoryIcon.COFFEE -> Res.string.category_icon_coffee
        CategoryIcon.HEALTH -> Res.string.category_icon_health
        CategoryIcon.FITNESS -> Res.string.category_icon_fitness
        CategoryIcon.EDUCATION -> Res.string.category_icon_education
        CategoryIcon.CLOTHING -> Res.string.category_icon_clothing
        CategoryIcon.GIFT -> Res.string.category_icon_gift
        CategoryIcon.PET -> Res.string.category_icon_pet
        CategoryIcon.TRAVEL -> Res.string.category_icon_travel
        CategoryIcon.LEISURE -> Res.string.category_icon_leisure
        CategoryIcon.INTERNET -> Res.string.category_icon_internet
        CategoryIcon.ENERGY -> Res.string.category_icon_energy
        CategoryIcon.REPAIR -> Res.string.category_icon_repair
        CategoryIcon.SALARY -> Res.string.category_icon_salary
        CategoryIcon.WORK -> Res.string.category_icon_work
        CategoryIcon.REFUND -> Res.string.category_icon_refund
        CategoryIcon.YIELD -> Res.string.category_icon_yield
        CategoryIcon.OTHER -> Res.string.category_icon_other
        CategoryIcon.TAG -> Res.string.category_icon_tag
    },
)
