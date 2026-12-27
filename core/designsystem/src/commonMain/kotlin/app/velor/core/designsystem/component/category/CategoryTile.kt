package app.velor.core.designsystem.component.category

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.category_tile_all
import app.velor.core.designsystem.resources.ic_more
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val tileWidth = VelorTheme.sizing.tileWidth
private val tileMaxWidth = VelorTheme.sizing.tileWidth * 2
private val blockSize = VelorTheme.sizing.controlMd
private val nameGap = VelorTheme.spacing.xxs
private val tightNameGap = VelorTheme.spacing.xxs / 2
private const val NAME_MAX_LINES = 2

class CategoryTileItem(val icon: CategoryIcon, val name: String)

/**
 * Category choice with a large icon block and the name below. Selected, the block takes the primary colour and the
 * name turns to ink. The name takes up to two lines and the tile grows with its longest word. It is a radio option: put
 * tiles inside a `selectableGroup`, as [CategoryTileRow] does. With [singleLineName] the name stays on one line and
 * shrinks to fit instead.
 */
@Composable
fun CategoryTile(
    modifier: Modifier = Modifier,
    icon: DrawableResource,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    singleLineName: Boolean = false,
) {
    val colors = VelorTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    TileLayout(
        modifier = modifier
            .pointerInteraction(shape = RoundedCornerShape(VelorTheme.radius.large))
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        interactionSource = interactionSource,
        icon = icon,
        name = name,
        block = if (selected) colors.primary else colors.surface2,
        iconTint = if (selected) colors.onPrimary else colors.ink,
        nameColor = if (selected) colors.ink else colors.muted,
        singleLineName = singleLineName,
    )
}

/**
 * Horizontal strip of [CategoryTile]s that scrolls sideways. [onSeeAll], when set, adds a tile that opens the full
 * list; it is a button, not an option, so its block is outlined. On a compact window it scrolls with the strip as its
 * last item; on wider ones, where a mouse does not scroll sideways, it stays fixed at the end.
 */
@Composable
fun CategoryTileRow(
    modifier: Modifier = Modifier,
    items: List<CategoryTileItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    seeAllLabel: String = stringResource(Res.string.category_tile_all),
) {
    val seeAllFixed = LocalWindowWidthClass.current != WindowWidthClass.Compact
    Row(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            Row(modifier = Modifier.selectableGroup()) {
                items.forEachIndexed { index, item ->
                    CategoryTile(
                        icon = item.icon.drawable(),
                        name = item.name,
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                    )
                }
            }
            if (onSeeAll != null && !seeAllFixed) SeeAllTile(label = seeAllLabel, onClick = onSeeAll)
        }
        if (onSeeAll != null && seeAllFixed) SeeAllTile(label = seeAllLabel, onClick = onSeeAll)
    }
}

@Composable
private fun SeeAllTile(label: String, onClick: () -> Unit) {
    val colors = VelorTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    TileLayout(
        modifier = Modifier
            .pointerInteraction(shape = RoundedCornerShape(VelorTheme.radius.large))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        interactionSource = interactionSource,
        icon = Res.drawable.ic_more,
        name = label,
        block = colors.surface,
        blockBorder = colors.line,
        iconTint = colors.ink,
        nameColor = colors.muted,
    )
}

@Composable
private fun TileLayout(
    modifier: Modifier,
    interactionSource: MutableInteractionSource,
    icon: DrawableResource,
    name: String,
    block: Color,
    iconTint: Color,
    nameColor: Color,
    blockBorder: Color = Color.Transparent,
    singleLineName: Boolean = false,
) {
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Column(
        modifier = modifier
            .widthIn(min = tileWidth, max = tileMaxWidth)
            .width(IntrinsicSize.Min)
            .heightIn(min = blockSize),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Box(
            modifier = Modifier
                .size(blockSize)
                .clip(shape)
                .background(block)
                .border(VelorTheme.stroke.hairline, blockBorder, shape)
                .indication(interactionSource, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconLg),
                painter = painterResource(icon),
                contentDescription = null,
                tint = iconTint,
            )
        }
        Text(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (singleLineName) tightNameGap else nameGap),
            text = name,
            variant = TextVariant.Caption,
            color = nameColor,
            textAlign = TextAlign.Center,
            maxLines = if (singleLineName) 1 else NAME_MAX_LINES,
            overflow = if (singleLineName) TextOverflow.Clip else TextOverflow.Ellipsis,
            shrinkToFit = singleLineName,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            CategoryTileRow(
                items = listOf(
                    CategoryTileItem(CategoryIcon.GROCERIES, "Mercado"),
                    CategoryTileItem(CategoryIcon.COFFEE, "Cafeteria"),
                    CategoryTileItem(CategoryIcon.HEALTH, "Saúde"),
                    CategoryTileItem(CategoryIcon.TRAVEL, "Viagens"),
                    CategoryTileItem(CategoryIcon.HOME, "Moradia"),
                ),
                selectedIndex = 1,
                onSelect = {},
                onSeeAll = {},
            )
            CategoryTileRow(
                items = listOf(
                    CategoryTileItem(CategoryIcon.TRAVEL, "Investment income"),
                    CategoryTileItem(CategoryIcon.HEALTH, "Reimbursement"),
                    CategoryTileItem(CategoryIcon.HOME, "Other"),
                ),
                selectedIndex = 0,
                onSelect = {},
            )
        }
    }
}
