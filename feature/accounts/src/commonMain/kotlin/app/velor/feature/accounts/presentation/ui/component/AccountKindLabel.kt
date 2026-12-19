package app.velor.feature.accounts.presentation.ui.component

import app.velor.core.domain.finance.model.AccountKind
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_kind_benefit
import app.velor.feature.accounts.resources.account_kind_cash
import app.velor.feature.accounts.resources.account_kind_checking
import app.velor.feature.accounts.resources.account_kind_crypto
import app.velor.feature.accounts.resources.account_kind_international
import app.velor.feature.accounts.resources.account_kind_investment
import app.velor.feature.accounts.resources.account_kind_other
import app.velor.feature.accounts.resources.account_kind_savings
import org.jetbrains.compose.resources.StringResource

internal val AccountKind.label: StringResource
    get() = when (this) {
        AccountKind.CHECKING -> Res.string.account_kind_checking
        AccountKind.SAVINGS -> Res.string.account_kind_savings
        AccountKind.CASH -> Res.string.account_kind_cash
        AccountKind.BENEFIT -> Res.string.account_kind_benefit
        AccountKind.INVESTMENT -> Res.string.account_kind_investment
        AccountKind.CRYPTO -> Res.string.account_kind_crypto
        AccountKind.INTERNATIONAL -> Res.string.account_kind_international
        AccountKind.OTHER -> Res.string.account_kind_other
    }
