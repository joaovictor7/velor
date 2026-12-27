package app.velor.core.designsystem.component.bank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val tileMinHeight = VelorTheme.sizing.tileMinHeight
private val tileMinWidth = VelorTheme.sizing.tileMinWidth
private val tileGap = VelorTheme.spacing.xs
private const val LARGE_FONT_SCALE = 1.3f

class BankTileItem(
    val name: String,
    val sigla: String,
    val logoUrl: String? = null,
    val icon: DrawableResource? = null,
)

/**
 * Bank choice for the first account: large logo (or the letters, or [icon] in their place) over the name, with a
 * primary border when [selected]. The height grows with the font. It is a radio option, so put it inside a
 * `selectableGroup`, as [BankTileGrid] does.
 */
@Composable
fun BankTile(
    modifier: Modifier = Modifier,
    name: String,
    sigla: String,
    logoUrl: String? = null,
    icon: DrawableResource? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Column(
        modifier = modifier
            .heightIn(min = tileMinHeight)
            .clip(shape)
            .background(colors.surface, shape)
            .pointerInteraction(shape = shape)
            .border(VelorTheme.stroke.regular, if (selected) colors.primary else colors.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(VelorTheme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs, Alignment.CenterVertically),
    ) {
        if (icon == null) {
            Sigla(text = sigla, size = SiglaSize.Medium, imageUrl = logoUrl)
        } else {
            IconMark(icon = icon)
        }
        Text(
            text = name,
            variant = TextVariant.Label,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun IconMark(icon: DrawableResource) {
    val colors = VelorTheme.colors
    Box(
        modifier = Modifier
            .size(SiglaSize.Medium.size)
            .background(colors.surface2, RoundedCornerShape(SiglaSize.Medium.radius)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconLg),
            painter = painterResource(icon),
            contentDescription = null,
            tint = colors.ink,
        )
    }
}

/**
 * Tiles in rows of two to four, as many as fit the width, or two with large text; every tile of a row has the same
 * height.
 */
@Composable
fun BankTileGrid(
    modifier: Modifier = Modifier,
    items: List<BankTileItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val columns = if (density.fontScale >= LARGE_FONT_SCALE) {
            MIN_BANK_COLUMNS
        } else {
            with(density) { bankColumns(maxWidth.toPx(), tileMinWidth.toPx(), tileGap.toPx()) }
        }
        Column(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(tileGap),
        ) {
            items.withIndex().chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(tileGap),
                ) {
                    rowItems.forEach { (index, item) ->
                        BankTile(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            name = item.name,
                            sigla = item.sigla,
                            logoUrl = item.logoUrl,
                            icon = item.icon,
                            selected = index == selectedIndex,
                            onClick = { onSelect(index) },
                        )
                    }
                    repeat(columns - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        BankTileGrid(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            items = listOf(
                BankTileItem("Nubank", "N"),
                BankTileItem("Inter", "I"),
                BankTileItem("Itaú", "I"),
                BankTileItem("Bradesco", "B"),
                BankTileItem("Caixa", "C"),
                BankTileItem("Outro", "+"),
            ),
            selectedIndex = 1,
            onSelect = {},
        )
    }
}
