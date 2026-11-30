package com.obhirup.attendease.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith

/**
 * Centralized motion specs that return zero-duration / instant transitions whenever [disableAnimations]
 * is active, and smooth Material 3 fade-through + subtle directional slide otherwise.
 */
object AppTransitions {
    const val TAB_TRANSITION_MS: Int = 220
    const val NAV_BAR_SLIDE_MS: Int = 220
    const val NAV_BAR_FADE_MS: Int = 180
    const val ROUTE_TRANSITION_MS: Int = 240
    const val COMPONENT_COLOR_MS: Int = 200

    fun durationMillis(
        disableAnimations: Boolean = false,
        normalMillis: Int,
    ): Int = if (disableAnimations) 0 else normalMillis

    fun <T> tweenSpec(
        disableAnimations: Boolean = false,
        normalMillis: Int = ROUTE_TRANSITION_MS,
    ): FiniteAnimationSpec<T> = if (disableAnimations) {
        snap()
    } else {
        tween(durationMillis = normalMillis, easing = FastOutSlowInEasing)
    }

    fun tabEnterTransition(
        disableAnimations: Boolean = false,
        direction: Int,
    ): EnterTransition {
        if (disableAnimations) return EnterTransition.None
        val dir = if (direction >= 0) 1 else -1
        return fadeIn(
            animationSpec = tween(durationMillis = TAB_TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + slideInHorizontally(
            animationSpec = tween(durationMillis = TAB_TRANSITION_MS, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth -> dir * (fullWidth / 18) },
        )
    }

    fun tabExitTransition(
        disableAnimations: Boolean = false,
        direction: Int,
    ): ExitTransition {
        if (disableAnimations) return ExitTransition.None
        val dir = if (direction >= 0) 1 else -1
        return fadeOut(
            animationSpec = tween(durationMillis = TAB_TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + slideOutHorizontally(
            animationSpec = tween(durationMillis = TAB_TRANSITION_MS, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> -dir * (fullWidth / 18) },
        )
    }

    fun tabContentTransform(
        disableAnimations: Boolean = false,
        direction: Int,
    ): ContentTransform =
        tabEnterTransition(disableAnimations, direction) togetherWith
            tabExitTransition(disableAnimations, direction)

    fun screenEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition {
        if (disableAnimations) return EnterTransition.None
        return fadeIn(
            animationSpec = tween(durationMillis = ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + slideInVertically(
            animationSpec = tween(durationMillis = ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
            initialOffsetY = { fullHeight -> fullHeight / 28 },
        )
    }

    fun screenExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition {
        if (disableAnimations) return ExitTransition.None
        return fadeOut(
            animationSpec = tween(durationMillis = ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
        ) + slideOutVertically(
            animationSpec = tween(durationMillis = ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
            targetOffsetY = { fullHeight -> fullHeight / 28 },
        )
    }

    fun navBarEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition {
        if (disableAnimations) return EnterTransition.None
        return fadeIn(
            animationSpec = tween(durationMillis = NAV_BAR_FADE_MS, easing = FastOutSlowInEasing),
        ) + slideInVertically(
            animationSpec = tween(durationMillis = NAV_BAR_SLIDE_MS, easing = FastOutSlowInEasing),
            initialOffsetY = { fullHeight -> fullHeight },
        )
    }

    fun navBarExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition {
        if (disableAnimations) return ExitTransition.None
        return fadeOut(
            animationSpec = tween(durationMillis = NAV_BAR_FADE_MS, easing = FastOutSlowInEasing),
        ) + slideOutVertically(
            animationSpec = tween(durationMillis = NAV_BAR_SLIDE_MS, easing = FastOutSlowInEasing),
            targetOffsetY = { fullHeight -> fullHeight },
        )
    }
}
