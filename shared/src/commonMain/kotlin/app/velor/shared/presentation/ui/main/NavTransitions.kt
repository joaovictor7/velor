package app.velor.shared.presentation.ui.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene

internal class NavTransitions(
    val forward: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform,
    val pop: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform,
    val predictivePop: AnimatedContentTransitionScope<Scene<NavKey>>.(Int) -> ContentTransform,
)

internal fun noNavTransitions() = NavTransitions(
    forward = { EnterTransition.None togetherWith ExitTransition.None },
    pop = { EnterTransition.None togetherWith ExitTransition.None },
    predictivePop = { EnterTransition.None togetherWith ExitTransition.None },
)

internal expect fun platformNavTransitions(): NavTransitions
