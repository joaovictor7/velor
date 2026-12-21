package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_cloud_unsent
import app.velor.core.designsystem.resources.ledger_entry_unsent
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Puts the "not in your account yet" seal (a crossed-out cloud in the expense color, on a circle of the background
 * color) on the bottom end corner of [content], hanging outside of it, while [unsent]. The layout of [content] never
 * changes, so the parent must leave room for the seal. Decorative: whoever uses it also applies [unsentState].
 */
@Composable
fun UnsentBadge(
    modifier: Modifier = Modifier,
    unsent: Boolean,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        content()
        if (unsent) {
            val overhang = VelorTheme.spacing.badgeOverhang
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = overhang, y = overhang)
                    .size(VelorTheme.sizing.unsentBadge)
                    .background(VelorTheme.colors.bg, CircleShape)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconXs),
                    painter = painterResource(Res.drawable.ic_cloud_unsent),
                    contentDescription = null,
                    tint = VelorTheme.colors.expense,
                )
            }
        }
    }
}

/** Says, as the state of the element, that it is not in the account yet while [unsent]. */
@Composable
fun Modifier.unsentState(unsent: Boolean): Modifier {
    if (!unsent) return this
    val spoken = stringResource(Res.string.ledger_entry_unsent)
    return semantics(mergeDescendants = true) { stateDescription = spoken }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            UnsentBadge(unsent = true) { CategoryBadge(icon = CategoryIcon.GROCERIES) }
            UnsentBadge(unsent = true) { Sigla(text = "IN") }
            UnsentBadge(unsent = false) { CategoryBadge(icon = CategoryIcon.GROCERIES) }
        }
    }
}
