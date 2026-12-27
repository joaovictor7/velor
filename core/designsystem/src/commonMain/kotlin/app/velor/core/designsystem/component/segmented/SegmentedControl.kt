package app.velor.core.designsystem.component.segmented

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_flow_expense
import app.velor.core.designsystem.resources.ic_flow_income
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.jvm.JvmName

private const val DISABLED_ALPHA = 0.4f
private val containerPadding = VelorTheme.spacing.xxs
private val segmentHeight = VelorTheme.sizing.controlSm

/**
 * Option of a [SegmentedControl]; [description] is required for the screen reader when there is no [text].
 * [selectedColor] is a flow color: it fills the option when selected and tints only its icon when not.
 */
class SegmentedOption(
    val text: String? = null,
    val icon: DrawableResource? = null,
    val description: String? = null,
    val selectedColor: Color = Color.Unspecified,
) {
    init {
        require(text != null || (icon != null && description != null)) {
            "An option needs text, or icon and description"
        }
    }
}

@Composable
fun SegmentedControl(
    modifier: Modifier = Modifier,
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    columns: Int = options.size,
    onSelect: (Int) -> Unit,
) {
    SegmentedControl(
        modifier = modifier,
        options = options.map { SegmentedOption(text = it) },
        selectedIndex = selectedIndex,
        enabled = enabled,
        columns = columns,
        onSelect = onSelect,
    )
}

/** Splits the options in rows of [columns], for text that does not fit in a single row. */
@JvmName("SegmentedControlWithOptions")
@Composable
fun SegmentedControl(
    modifier: Modifier = Modifier,
    options: List<SegmentedOption>,
    selectedIndex: Int,
    enabled: Boolean = true,
    columns: Int = options.size,
    onSelect: (Int) -> Unit,
) {
    val colors = VelorTheme.colors
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .background(colors.surface2, RoundedCornerShape(VelorTheme.radius.large))
            .padding(containerPadding)
            .selectableGroup(),
    ) {
        options.withIndex().chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row {
                row.forEach { (index, option) ->
                    Segment(
                        option = option,
                        selected = index == selectedIndex,
                        enabled = enabled,
                        onSelect = { onSelect(index) },
                    )
                }
                repeat(columns - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.Segment(option: SegmentedOption, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.medium)
    val colored = option.selectedColor.isSpecified
    val background = when {
        !selected -> Color.Transparent
        colored -> option.selectedColor
        else -> colors.surface
    }
    val content = when {
        selected && colored -> colors.onFlow
        selected || colored -> colors.ink
        else -> colors.muted
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = segmentHeight)
            .background(background, shape)
            .clip(shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .then(
                if (option.description != null) {
                    Modifier.semantics { contentDescription = option.description }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = VelorTheme.spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
        ) {
            if (option.icon != null) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconSm),
                    painter = painterResource(option.icon),
                    contentDescription = null,
                    tint = if (colored && !selected) option.selectedColor else content,
                )
            }
            if (option.text != null) {
                Text(
                    text = option.text,
                    variant = TextVariant.Label,
                    color = content,
                    maxLines = 1,
                    shrinkToFit = true,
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
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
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
            SegmentedControl(
                modifier = Modifier.fillMaxWidth(),
                options = listOf("Uma vez", "Parcelado", "Mensal", "Anual"),
                selectedIndex = 3,
                columns = 2,
            ) { }
            SegmentedControl(
                modifier = Modifier.fillMaxWidth(),
                options = listOf(
                    SegmentedOption(
                        text = "Entrada",
                        icon = Res.drawable.ic_flow_income,
                        selectedColor = VelorTheme.colors.flowIncome,
                    ),
                    SegmentedOption(
                        text = "Saída",
                        icon = Res.drawable.ic_flow_expense,
                        selectedColor = VelorTheme.colors.flowExpense,
                    ),
                ),
                selectedIndex = 0,
            ) { }
        }
    }
}
