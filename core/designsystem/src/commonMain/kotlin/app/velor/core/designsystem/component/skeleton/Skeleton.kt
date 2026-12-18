package app.velor.core.designsystem.component.skeleton

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.ledger.LedgerRow
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.skeleton_loading
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

private const val CROSSFADE_MS = 200

/**
 * Shows [placeholder] while [loading] is true and [content] otherwise, with a short crossfade.
 * The placeholder is exposed to accessibility as a single "loading" node, and its blocks shimmer in
 * phase unless an outer [ShimmerProvider] already drives them.
 */
@Composable
fun Skeleton(
    modifier: Modifier = Modifier,
    loading: Boolean,
    placeholder: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val description = stringResource(Res.string.skeleton_loading)
    ShimmerProvider {
        Crossfade(
            modifier = modifier,
            targetState = loading,
            animationSpec = tween(durationMillis = CROSSFADE_MS),
            label = "Skeleton",
        ) { isLoading ->
            if (isLoading) {
                Box(modifier = Modifier.clearAndSetSemantics { contentDescription = description }) {
                    placeholder()
                }
            } else {
                content()
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.semiLarge)) {
            Skeleton(
                loading = true,
                placeholder = { LedgerRowSkeleton() },
                content = { Text(text = "Loaded") },
            )
            Skeleton(
                loading = false,
                placeholder = { LedgerRowSkeleton() },
                content = {
                    LedgerRow(sigla = "in", title = "Mercado", amountCents = -18742, onClick = { })
                },
            )
        }
    }
}
