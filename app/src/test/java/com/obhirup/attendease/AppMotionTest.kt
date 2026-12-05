package com.obhirup.attendease

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.unit.dp
import com.obhirup.attendease.ui.theme.AppMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMotionTest {

    @Test
    fun `disableAnimations resolves every motion spec, scheme, duration, and transition to instant`() {
        assertEquals(0, AppMotion.durationMillis(disableAnimations = true, normalMillis = 220))
        assertEquals(220, AppMotion.durationMillis(disableAnimations = false, normalMillis = 220))

        assertTrue(AppMotion.spatialSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppMotion.spatialSpec<Float>(disableAnimations = true, visibilityThreshold = 0.01f) is SnapSpec)
        assertTrue(AppMotion.fastSpatialSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppMotion.effectsSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppMotion.effectsTweenSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppMotion.overscrollReboundSpec(disableAnimations = true) is SnapSpec)

        val disabledScheme = AppMotion.motionScheme(disableAnimations = true)
        assertTrue(disabledScheme.defaultSpatialSpec<Float>() is SnapSpec)
        assertTrue(disabledScheme.fastSpatialSpec<Float>() is SnapSpec)
        assertTrue(disabledScheme.slowSpatialSpec<Float>() is SnapSpec)
        assertTrue(disabledScheme.defaultEffectsSpec<Float>() is SnapSpec)
        assertTrue(disabledScheme.fastEffectsSpec<Float>() is SnapSpec)
        assertTrue(disabledScheme.slowEffectsSpec<Float>() is SnapSpec)

        assertEquals(EnterTransition.None, AppMotion.forwardOpenEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppMotion.forwardOpenExitTransition(disableAnimations = true))
        assertEquals(EnterTransition.None, AppMotion.minimalBackEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppMotion.minimalBackExitTransition(disableAnimations = true))

        val forwardTransform = AppMotion.forwardOpenContentTransform(disableAnimations = true)
        assertEquals(EnterTransition.None, forwardTransform.targetContentEnter)
        assertEquals(ExitTransition.None, forwardTransform.initialContentExit)

        val backTransform = AppMotion.minimalBackContentTransform(disableAnimations = true)
        assertEquals(EnterTransition.None, backTransform.targetContentEnter)
        assertEquals(ExitTransition.None, backTransform.initialContentExit)
    }

    @Test
    fun `enabled motion tokens match Mornye M3 Expressive specs and transitions`() {
        val spatial = AppMotion.spatialSpec<Float>(disableAnimations = false) as SpringSpec
        assertEquals(0.80f, spatial.dampingRatio, 0.001f)
        assertEquals(380f, spatial.stiffness, 0.001f)

        val effects = AppMotion.effectsSpec<Float>(disableAnimations = false) as SpringSpec
        assertEquals(1.0f, effects.dampingRatio, 0.001f)

        val effectsTween = AppMotion.effectsTweenSpec<Float>(disableAnimations = false)
        assertTrue(effectsTween is TweenSpec)

        val rebound = AppMotion.overscrollReboundSpec(disableAnimations = false) as SpringSpec
        assertEquals(0.75f, rebound.dampingRatio, 0.001f)

        assertTrue(AppMotion.OVERSCROLL_MAX_OFFSET in 56.dp..64.dp)
        assertTrue(AppMotion.MINIMAL_BACK_DURATION_MS in 120..150)
        assertEquals(0.94f, AppMotion.FORWARD_OPEN_INITIAL_SCALE, 0.001f)

        assertNotEquals(EnterTransition.None, AppMotion.forwardOpenEnterTransition(disableAnimations = false))
        assertNotEquals(ExitTransition.None, AppMotion.forwardOpenExitTransition(disableAnimations = false))
        assertNotEquals(EnterTransition.None, AppMotion.minimalBackEnterTransition(disableAnimations = false))
        assertNotEquals(ExitTransition.None, AppMotion.minimalBackExitTransition(disableAnimations = false))
    }
}
