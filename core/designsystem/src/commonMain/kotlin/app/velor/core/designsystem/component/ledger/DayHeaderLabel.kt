package app.velor.core.designsystem.component.ledger

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

private const val MAX_LABEL_SHARE = 0.6f

/** Caps a header label at part of the row, so a long one wraps or is cut instead of squeezing the totals. */
internal fun Modifier.dayHeaderLabel(): Modifier = layout { measurable, constraints ->
    val bounded = if (constraints.hasBoundedWidth) {
        constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth * MAX_LABEL_SHARE).toInt())
    } else {
        constraints
    }
    val placeable = measurable.measure(bounded)
    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}
