package app.velor.core.designsystem.component.account

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.account_kind_benefit
import app.velor.core.designsystem.resources.account_kind_cash
import app.velor.core.designsystem.resources.account_kind_checking
import app.velor.core.designsystem.resources.account_kind_checking_short
import app.velor.core.designsystem.resources.account_kind_crypto
import app.velor.core.designsystem.resources.account_kind_international
import app.velor.core.designsystem.resources.account_kind_international_short
import app.velor.core.designsystem.resources.account_kind_investment
import app.velor.core.designsystem.resources.account_kind_other
import app.velor.core.designsystem.resources.account_kind_savings
import app.velor.core.designsystem.resources.account_kind_savings_short
import app.velor.core.designsystem.resources.ic_account_benefit
import app.velor.core.designsystem.resources.ic_account_cash
import app.velor.core.designsystem.resources.ic_account_checking
import app.velor.core.designsystem.resources.ic_account_crypto
import app.velor.core.designsystem.resources.ic_account_international
import app.velor.core.designsystem.resources.ic_account_investments
import app.velor.core.designsystem.resources.ic_account_other
import app.velor.core.designsystem.resources.ic_account_savings
import app.velor.core.domain.finance.model.AccountKind
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

val AccountKind.icon: DrawableResource
    get() = when (this) {
        AccountKind.CHECKING -> Res.drawable.ic_account_checking
        AccountKind.SAVINGS -> Res.drawable.ic_account_savings
        AccountKind.OTHER -> Res.drawable.ic_account_other
        AccountKind.CASH -> Res.drawable.ic_account_cash
        AccountKind.BENEFIT -> Res.drawable.ic_account_benefit
        AccountKind.INVESTMENT -> Res.drawable.ic_account_investments
        AccountKind.CRYPTO -> Res.drawable.ic_account_crypto
        AccountKind.INTERNATIONAL -> Res.drawable.ic_account_international
    }

@Composable
fun AccountKind.label(): String = stringResource(
    when (this) {
        AccountKind.CHECKING -> Res.string.account_kind_checking
        AccountKind.SAVINGS -> Res.string.account_kind_savings
        AccountKind.CASH -> Res.string.account_kind_cash
        AccountKind.BENEFIT -> Res.string.account_kind_benefit
        AccountKind.INVESTMENT -> Res.string.account_kind_investment
        AccountKind.CRYPTO -> Res.string.account_kind_crypto
        AccountKind.INTERNATIONAL -> Res.string.account_kind_international
        AccountKind.OTHER -> Res.string.account_kind_other
    },
)

/** [label] for where a "Type" title is already above it: "Corrente" instead of "Conta corrente". */
@Composable
fun AccountKind.shortLabel(): String = when (this) {
    AccountKind.CHECKING -> stringResource(Res.string.account_kind_checking_short)
    AccountKind.SAVINGS -> stringResource(Res.string.account_kind_savings_short)
    AccountKind.INTERNATIONAL -> stringResource(Res.string.account_kind_international_short)
    else -> label()
}
