package app.velor.core.designsystem.component.segmented

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private const val DISABLED_ALPHA = 0.4f
private val containerPadding = 4.dp
private val segmentHeight = 38.dp

@Composable
fun SegmentedControl(
    modifier: Modifier = Modifier,
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    val colors = VelorTheme.colors
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .background(colors.surface2, RoundedCornerShape(VelorTheme.radius.large))
            .padding(containerPadding),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            val shape = RoundedCornerShape(VelorTheme.radius.medium)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(segmentHeight)
                    .background(if (selected) colors.surface else Color.Transparent, shape)
                    .clip(shape)
                    .selectable(selected = selected, enabled = enabled, role = Role.Tab) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option,
                    variant = TextVariant.Label,
                    color = if (selected) colors.ink else colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.semiLarge),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
        ) {
            SegmentedControl(
                modifier = Modifier.fillMaxWidth(),
                options = listOf("Despesa", "Receita"),
                selectedIndex = 0,
            ) { }
            SegmentedControl(
                modifier = Modifier.fillMaxWidth(),
                options = listOf("Claro", "Escuro", "Auto"),
                selectedIndex = 2,
            ) { }
        }
    }
}
