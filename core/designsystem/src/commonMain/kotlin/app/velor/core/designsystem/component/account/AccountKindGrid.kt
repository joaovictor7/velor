package app.velor.core.designsystem.component.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.category.CategoryTile
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AccountKind

private const val COLUMNS = 4

/** Single choice among every [AccountKind], up to four per row; fewer when the names need more room. */
@Composable
fun AccountKindGrid(
    modifier: Modifier = Modifier,
    selected: AccountKind?,
    onSelect: (AccountKind) -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        maxItemsInEachRow = COLUMNS,
    ) {
        AccountKind.entries.forEach { kind ->
            CategoryTile(
                icon = kind.icon,
                name = kind.shortLabel(),
                selected = kind == selected,
                onClick = { onSelect(kind) },
            )
        }
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Large text", fontScale = 1.5f)
private fun GridPreview() {
    VelorTheme {
        AccountKindGrid(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            selected = AccountKind.BENEFIT,
            onSelect = {},
        )
    }
}
