package app.velor.core.designsystem.component.navigation

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.resources.ic_nav_accounts
import app.velor.core.designsystem.resources.ic_nav_analytics
import app.velor.core.designsystem.resources.ic_nav_home
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.designsystem.theme.VelorTheme

private val sideNavWidth = VelorTheme.sizing.sideNavWidth
private val sideNavHorizontalPadding = VelorTheme.spacing.md

@Composable
fun SideNav(
    modifier: Modifier = Modifier,
    items: List<NavBarItem>,
    action: NavAction? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    NavPanel(modifier = modifier, width = sideNavWidth, horizontalPadding = sideNavHorizontalPadding) {
        NavBrand(text = "VELOR", compact = false)
        if (action != null) NavActionButton(action = action, compact = false)
        items.forEach { item ->
            NavItem(
                icon = item.icon,
                label = item.label,
                selected = item.selected,
                shortcut = item.shortcut,
                onClick = item.onClick,
            )
        }
        if (footer != null) {
            Spacer(modifier = Modifier.weight(1f))
            footer()
        }
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Desktop", widthDp = 1280, heightDp = 800)
private fun Preview() {
    VelorTheme {
        SideNav(
            items = listOf(
                NavBarItem(Res.drawable.ic_nav_home, "Início", selected = true, shortcut = "1") { },
                NavBarItem(Res.drawable.ic_nav_ledger, "Extrato", selected = false, shortcut = "2") { },
                NavBarItem(Res.drawable.ic_nav_analytics, "Análises", selected = false, shortcut = "3") { },
                NavBarItem(Res.drawable.ic_nav_accounts, "Contas", selected = false, shortcut = "4") { },
            ),
            action = NavAction(
                label = "Novo lançamento",
                shortcut = "N",
                options = listOf(NavActionOption(flow = FlowType.Expense) { }),
            ),
            footer = {
                NavItem(icon = Res.drawable.ic_config_filled, label = "Ajustes", role = Role.Button) { }
                NavUser(initials = "NM", label = "nome@email.com")
            },
        )
    }
}
