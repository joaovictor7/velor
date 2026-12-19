package app.velor.feature.accounts.analytic.screen

import app.velor.feature.accounts.analytic.AccountsModuleAnalytic

internal object AccountsScreenAnalytic : AccountsModuleAnalytic() {
    override val screen = "accounts"
}

internal object AccountDetailScreenAnalytic : AccountsModuleAnalytic() {
    override val screen = "account_detail"
}

internal object AccountEditScreenAnalytic : AccountsModuleAnalytic() {
    override val screen = "account_edit"
}
