package app.velor.core.designsystem.component.flow

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.flow_expense
import app.velor.core.designsystem.resources.flow_income
import app.velor.core.designsystem.resources.flow_transfer
import app.velor.core.designsystem.resources.ic_flow_expense
import app.velor.core.designsystem.resources.ic_flow_income
import app.velor.core.designsystem.resources.ic_flow_transfer
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

val FlowType.icon: DrawableResource
    get() = when (this) {
        FlowType.Income -> Res.drawable.ic_flow_income
        FlowType.Expense -> Res.drawable.ic_flow_expense
        FlowType.Transfer -> Res.drawable.ic_flow_transfer
    }

@Composable
fun FlowType.color(): Color {
    val colors = VelorTheme.colors
    return when (this) {
        FlowType.Income -> colors.flowIncome
        FlowType.Expense -> colors.flowExpense
        FlowType.Transfer -> colors.flowTransfer
    }
}

@Composable
fun FlowType.label(): String = stringResource(
    when (this) {
        FlowType.Income -> Res.string.flow_income
        FlowType.Expense -> Res.string.flow_expense
        FlowType.Transfer -> Res.string.flow_transfer
    },
)
