package app.velor.core.designsystem.extension

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.dimension.screenMargin

@Composable
fun Modifier.horizontalScreenMargin() = padding(horizontal = screenMargin)

@Composable
fun Modifier.topScreenMargin() = padding(top = screenMargin)

@Composable
fun Modifier.screenMargin() = topScreenMargin().horizontalScreenMargin()

@Composable
fun Modifier.applyIf(
    isAble: Boolean,
    onModifier: @Composable Modifier.() -> Modifier
): Modifier = also {
    if (isAble) return onModifier()
}
