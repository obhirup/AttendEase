package com.obhirup.attendease.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.obhirup.attendease.ui.theme.AppMotion

/**
 * Centralized transition facade backed by [AppMotion] M3 Expressive specs, returning zero-duration
 * / instant transitions whenever [disableAnimations] is `true`.
 */
object AppTransitions {
    const val TAB_TRANSITION_MS: Int = 220
    const val NAV_BAR_SLIDE_MS: Int = 220
    const val NAV_BAR_FADE_MS: Int = AppMotion.MINIMAL_BACK_DURATION_MS
    const val ROUTE_TRANSITION_MS: Int = AppMotion.MINIMAL_BACK_DURATION_MS
    const val COMPONENT_COLOR_MS: Int = AppMotion.EFFECTS_TWEEN_MS

    fun durationMillis(
        disableAnimations: Boolean = false,
        normalMillis: Int,
    ): Int = AppMotion.durationMillis(disableAnimations = disableAnimations, normalMillis = normalMillis)

    fun <T> tweenSpec(
        disableAnimations: Boolean = false,
        normalMillis: Int = ROUTE_TRANSITION_MS,
    ): FiniteAnimationSpec<T> = AppMotion.effectsTweenSpec(
        disableAnimations = disableAnimations,
        normalMillis = normalMillis,
    )

    fun <T> spatialSpec(
        disableAnimations: Boolean = false,
    ): FiniteAnimationSpec<T> = AppMotion.spatialSpec(disableAnimations = disableAnimations)

    fun <T> effectsSpec(
        disableAnimations: Boolean = false,
    ): FiniteAnimationSpec<T> = AppMotion.effectsSpec(disableAnimations = disableAnimations)

    fun forwardOpenEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition = AppMotion.forwardOpenEnterTransition(disableAnimations = disableAnimations)

    fun forwardOpenExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = AppMotion.forwardOpenExitTransition(disableAnimations = disableAnimations)

    fun minimalBackEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition = AppMotion.minimalBackEnterTransition(disableAnimations = disableAnimations)

    fun minimalBackExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = AppMotion.minimalBackExitTransition(disableAnimations = disableAnimations)

    fun popEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition = AppMotion.popEnterTransition(disableAnimations = disableAnimations)

    fun popExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = AppMotion.popExitTransition(disableAnimations = disableAnimations)

    fun tapBackExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = AppMotion.tapBackExitTransition(disableAnimations = disableAnimations)

    fun sharedAxisXContentTransform(
        forward: Boolean,
        disableAnimations: Boolean = false,
    ): ContentTransform = AppMotion.sharedAxisXContentTransform(
        forward = forward,
        disableAnimations = disableAnimations,
    )

    fun forwardOpenContentTransform(
        disableAnimations: Boolean = false,
    ): ContentTransform = AppMotion.forwardOpenContentTransform(disableAnimations = disableAnimations)

    fun minimalBackContentTransform(
        disableAnimations: Boolean = false,
    ): ContentTransform = AppMotion.minimalBackContentTransform(disableAnimations = disableAnimations)

    fun tabEnterTransition(
        disableAnimations: Boolean = false,
        direction: Int,
    ): EnterTransition {
        if (disableAnimations) return EnterTransition.None
        val dir = if (direction >= 0) 1 else -1
        return fadeIn(
            animationSpec = AppMotion.effectsSpec(disableAnimations = false),
        ) + slideInHorizontally(
            animationSpec = AppMotion.spatialSpec(disableAnimations = false),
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
            animationSpec = AppMotion.effectsTweenSpec(
                disableAnimations = false,
                normalMillis = AppMotion.MINIMAL_BACK_DURATION_MS,
            ),
        ) + slideOutHorizontally(
            animationSpec = AppMotion.spatialSpec(disableAnimations = false),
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
    ): EnterTransition = forwardOpenEnterTransition(disableAnimations = disableAnimations)

    fun screenExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = tapBackExitTransition(disableAnimations = disableAnimations)

    fun navBarEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition {
        if (disableAnimations) return EnterTransition.None
        return fadeIn(
            animationSpec = AppMotion.effectsTweenSpec(
                disableAnimations = false,
                normalMillis = AppMotion.SHARED_AXIS_X_DURATION_MS,
            ),
        ) + slideInVertically(
            animationSpec = AppMotion.spatialSpec(disableAnimations = false),
            initialOffsetY = { fullHeight -> fullHeight },
        )
    }

    fun navBarScrimEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition = if (disableAnimations) {
        EnterTransition.None
    } else {
        fadeIn(
            animationSpec = AppMotion.effectsTweenSpec(
                disableAnimations = false,
                normalMillis = AppMotion.SHARED_AXIS_X_DURATION_MS,
            ),
        )
    }

    fun navBarScrimExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = AppMotion.minimalBackExitTransition(disableAnimations = disableAnimations)

    fun navBarExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition {
        if (disableAnimations) return ExitTransition.None
        return fadeOut(
            animationSpec = AppMotion.effectsTweenSpec(
                disableAnimations = false,
                normalMillis = AppMotion.MINIMAL_BACK_DURATION_MS,
            ),
        ) + slideOutVertically(
            animationSpec = AppMotion.spatialSpec(disableAnimations = false),
            targetOffsetY = { fullHeight -> fullHeight },
        )
    }
}
