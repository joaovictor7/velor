package app.velor.core.testing.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.text.TextLayoutResult
import kotlin.test.assertFalse
import kotlin.test.assertTrue

fun SemanticsNodeInteraction.assertWhole() {
    val node = fetchSemanticsNode()
    val bounds = node.boundsInWindow
    assertTrue(bounds.left >= 0f && bounds.right <= PHONE_WIDTH && bounds.bottom <= PHONE_HEIGHT, "$bounds")
    assertTrue(bounds.width >= node.size.width - 1f && bounds.height >= node.size.height - 1f, "$bounds ${node.size}")
    val layouts = mutableListOf<TextLayoutResult>()
    node.config.getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }?.action
        ?.let { readLayouts -> assertTrue(readLayouts(layouts)) }
    layouts.forEach { layout ->
        val ellipsized = (0 until layout.lineCount).any(layout::isLineEllipsized)
        val tooWide = (0 until layout.lineCount).any {
            layout.getLineRight(it) - layout.getLineLeft(it) > layout.size.width + 1f
        }
        val cut = layout.multiParagraph.didExceedMaxLines || ellipsized || tooWide
        assertFalse(cut, "text cut: ${layout.layoutInput.text}")
    }
}
