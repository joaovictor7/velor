package app.velor.shared.presentation.ui.main

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.defaultPredictivePopTransitionSpec

private const val FADE_MILLIS = 200

internal actual fun platformNavTransitions() = NavTransitions(
    forward = { fadeIn(tween(FADE_MILLIS)) togetherWith fadeOut(tween(FADE_MILLIS)) },
    pop = { fadeIn(tween(FADE_MILLIS)) togetherWith fadeOut(tween(FADE_MILLIS)) },
    predictivePop = defaultPredictivePopTransitionSpec<NavKey>(),
)
