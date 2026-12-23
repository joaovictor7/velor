package app.velor.core.designsystem.component.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.kbd.Kbd
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private const val ACTION_HOVER_ALPHA = 0.12f
private const val KBD_BORDER_ALPHA = 0.3f
private const val KBD_CONTENT_ALPHA = 0.8f
private val panelTopPadding = VelorTheme.spacing.lg
private val panelBottomPadding = VelorTheme.spacing.lg
private val panelGap = VelorTheme.spacing.xs
private val brandHeight = VelorTheme.sizing.controlSm
private val brandHorizontalPadding = VelorTheme.spacing.xs
private val brandBottomMargin = VelorTheme.spacing.md
private val actionHeight = VelorTheme.sizing.controlMd
private val compactActionWidth = VelorTheme.sizing.controlLg
private val actionHorizontalPadding = VelorTheme.spacing.md
private val actionGap = VelorTheme.spacing.sm
private val actionBottomMargin = VelorTheme.spacing.md
private val actionIconSize = VelorTheme.sizing.iconMd

@Composable
internal fun NavPanel(
    modifier: Modifier,
    width: Dp,
    horizontalPadding: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    Row(modifier = modifier.width(width).fillMaxHeight().background(colors.surface)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = panelTopPadding,
                    bottom = panelBottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(panelGap),
            content = content,
        )
        Box(modifier = Modifier.width(VelorTheme.stroke.hairline).fillMaxHeight().background(colors.line))
    }
}

@Composable
internal fun NavBrand(text: String, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = brandBottomMargin)
            .height(brandHeight)
            .padding(horizontal = brandHorizontalPadding),
        contentAlignment = if (compact) Alignment.Center else Alignment.CenterStart,
    ) {
        MaterialText(
            text = text,
            style = VelorTheme.typography.monoCaption.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.em,
            ),
            color = VelorTheme.colors.ink,
            maxLines = 1,
        )
    }
}

@Composable
internal fun NavActionButton(action: NavAction, compact: Boolean) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val menu = rememberNavActionMenuState()
    val sizeModifier = if (compact) {
        Modifier.size(width = compactActionWidth, height = actionHeight)
    } else {
        Modifier.fillMaxWidth().height(actionHeight)
    }
    Box(
        modifier = Modifier.fillMaxWidth().padding(bottom = actionBottomMargin),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = sizeModifier
                .clip(shape)
                .background(colors.primary)
                .pointerInteraction(shape = shape, hoverColor = colors.onPrimary.copy(alpha = ACTION_HOVER_ALPHA))
                .menuButtonSemantics(menu, action.options)
                .clickable(role = Role.Button, onClick = if (action.options.isEmpty()) action.onClick else menu::toggle)
                .padding(horizontal = actionHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (compact) Arrangement.Center else Arrangement.spacedBy(actionGap),
        ) {
            Icon(
                modifier = Modifier.size(actionIconSize),
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = action.label.takeIf { compact && !menu.visible },
                tint = colors.onPrimary,
            )
            if (!compact) {
                MaterialText(
                    modifier = Modifier.weight(1f),
                    text = action.label,
                    style = VelorTheme.typography.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = colors.onPrimary,
                    maxLines = 1,
                )
                if (action.shortcut != null) {
                    Kbd(
                        text = action.shortcut,
                        borderColor = colors.onPrimary.copy(alpha = KBD_BORDER_ALPHA),
                        contentColor = colors.onPrimary.copy(alpha = KBD_CONTENT_ALPHA),
                    )
                }
            }
        }
        NavActionMenu(
            state = menu,
            label = action.label,
            options = action.options,
            placement = NavActionMenuPlacement.Beside,
        )
    }
}
