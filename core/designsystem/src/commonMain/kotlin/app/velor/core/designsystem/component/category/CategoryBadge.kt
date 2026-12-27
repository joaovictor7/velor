package app.velor.core.designsystem.component.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.CategoryIcon
import org.jetbrains.compose.resources.painterResource

/** The mark of a category everywhere in the app; accounts keep using `Sigla`. Decorative: the name is beside it. */
@Composable
fun CategoryBadge(
    icon: CategoryIcon,
    modifier: Modifier = Modifier,
    size: SiglaSize = SiglaSize.Regular,
    selected: Boolean = false,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(size.radius)
    Box(
        modifier = modifier
            .size(size.size)
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface2, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(size.iconSize),
            painter = painterResource(icon.drawable()),
            contentDescription = null,
            tint = if (selected) colors.onPrimary else colors.ink,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            SiglaSize.entries.forEach {
                CategoryBadge(
                    modifier = Modifier.padding(end = VelorTheme.spacing.xs),
                    icon = CategoryIcon.GROCERIES,
                    size = it,
                )
            }
        }
    }
}
