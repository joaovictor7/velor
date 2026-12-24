package app.velor.core.designsystem.component.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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

/** Single choice among every [AccountKind], four per row. */
@Composable
fun AccountKindGrid(
    modifier: Modifier = Modifier,
    selected: AccountKind?,
    onSelect: (AccountKind) -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        AccountKind.entries.chunked(COLUMNS).forEach { rowKinds ->
            Row {
                rowKinds.forEach { kind ->
                    CategoryTile(
                        modifier = Modifier.weight(1f),
                        icon = kind.icon,
                        name = kind.shortLabel(),
                        selected = kind == selected,
                        onClick = { onSelect(kind) },
                        singleLineName = true,
                    )
                }
            }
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
