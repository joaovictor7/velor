package app.velor.core.designsystem.component.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.painterResource

private const val COLUMNS = 6

/** Single choice among every [CategoryIcon], six per row; each cell announces the icon name and its state. */
@Composable
fun CategoryIconGrid(
    selected: CategoryIcon?,
    onSelect: (CategoryIcon) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        CategoryIcon.entries.chunked(COLUMNS).forEach { rowIcons ->
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                rowIcons.forEach { icon ->
                    Cell(
                        modifier = Modifier.weight(1f),
                        icon = icon,
                        selected = icon == selected,
                        onClick = { onSelect(icon) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Cell(icon: CategoryIcon, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.medium)
    Box(
        modifier = modifier
            .heightIn(min = VelorTheme.sizing.controlMd)
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface2, shape)
            .pointerInteraction(shape = shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconLg),
            painter = painterResource(icon.drawable()),
            contentDescription = icon.label(),
            tint = if (selected) colors.onPrimary else colors.ink,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CategoryIconGrid(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            selected = CategoryIcon.COFFEE,
            onSelect = {},
        )
    }
}
