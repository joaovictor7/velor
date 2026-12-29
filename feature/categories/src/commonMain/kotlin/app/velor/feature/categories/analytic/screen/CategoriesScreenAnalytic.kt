package app.velor.feature.categories.analytic.screen

import app.velor.feature.categories.analytic.CategoriesModuleAnalytic

internal object CategoriesScreenAnalytic : CategoriesModuleAnalytic() {
    override val screen = "categories"
}

internal object CategoryEditScreenAnalytic : CategoriesModuleAnalytic() {
    override val screen = "category_edit"
}

internal object TagsScreenAnalytic : CategoriesModuleAnalytic() {
    override val screen = "tags"
}

internal object TagEditScreenAnalytic : CategoriesModuleAnalytic() {
    override val screen = "tag_edit"
}
