package app.velor.core.designsystem.component.skeleton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.theme.VelorTheme

private val titleWidth = 96.dp
private val actionWidth = 72.dp

/** The title of a section over its line; [withAction] reserves the text button on the right. */
@Composable
fun SectionHeaderSkeleton(
    modifier: Modifier = Modifier,
    withAction: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (withAction) VelorTheme.sizing.controlMd else VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(width = titleWidth, height = VelorTheme.spacing.sm)
            if (withAction) SkeletonBox(width = actionWidth, height = VelorTheme.spacing.md)
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ShimmerProvider {
            Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
                SectionHeaderSkeleton(withAction = true)
                repeat(2) { LedgerRowSkeleton(index = it) }
            }
        }
    }
}
