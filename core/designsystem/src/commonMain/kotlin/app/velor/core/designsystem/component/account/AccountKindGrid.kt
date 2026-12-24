package app.velor.core.designsystem.component.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.category.CategoryTile
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AccountKind

private const val COLUMNS = 4
private const val NARROW_COLUMNS = 2
private val nameMinWidth = VelorTheme.sizing.tileWidth - VelorTheme.spacing.xxs

/**
 * Single choice among every [AccountKind], four per row, or two when the names would not fit (narrow width or large
 * text).
 */
@Composable
fun AccountKindGrid(
    modifier: Modifier = Modifier,
    selected: AccountKind?,
    onSelect: (AccountKind) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val namesFit = maxWidth / COLUMNS >= nameMinWidth * LocalDensity.current.fontScale
        Column(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            AccountKind.entries.chunked(if (namesFit) COLUMNS else NARROW_COLUMNS).forEach { rowKinds ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    rowKinds.forEach { kind ->
                        CategoryTile(
                            modifier = Modifier.weight(1f),
                            icon = kind.icon,
                            name = kind.shortLabel(),
                            selected = kind == selected,
                            onClick = { onSelect(kind) },
                        )
                    }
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
