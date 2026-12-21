package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.CategoryIcon

private val outlineGap = VelorTheme.stroke.regular

/**
 * Draws a dashed outline in the expense color around [content] while [unsent], spaced from it and outside its
 * bounds (the layout never changes, so the parent must leave room for the outline). [radius] is the corner radius
 * of [content]. Decorative: whoever uses it says it out loud.
 */
@Composable
fun UnsentOutline(
    unsent: Boolean,
    radius: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val color = VelorTheme.colors.expense
    val width = VelorTheme.stroke.dashed
    val drawn = if (unsent) {
        modifier.drawBehind {
            val reach = (outlineGap + width / 2).toPx()
            val dash = width.toPx() * 2
            drawRoundRect(
                color = color,
                topLeft = Offset(-reach, -reach),
                size = Size(size.width + reach * 2, size.height + reach * 2),
                cornerRadius = CornerRadius(radius.toPx() + reach),
                style = Stroke(width = width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
            )
        }
    } else {
        modifier
    }
    Box(modifier = drawn) { content() }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            UnsentOutline(unsent = true, radius = VelorTheme.radius.medium) {
                CategoryBadge(icon = CategoryIcon.GROCERIES)
            }
            UnsentOutline(unsent = true, radius = VelorTheme.radius.medium) { Sigla(text = "IN") }
            UnsentOutline(unsent = false, radius = VelorTheme.radius.medium) {
                CategoryBadge(icon = CategoryIcon.GROCERIES)
            }
        }
    }
}
