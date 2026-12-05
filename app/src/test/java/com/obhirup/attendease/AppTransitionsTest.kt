package com.obhirup.attendease

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.theme.AppMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTransitionsTest {

    @Test
    fun `disableAnimations forces zero duration and instant transitions everywhere`() {
        assertEquals(0, AppTransitions.durationMillis(disableAnimations = true, normalMillis = 240))
        assertEquals(240, AppTransitions.durationMillis(disableAnimations = false, normalMillis = 240))

        assertTrue(AppTransitions.tweenSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppTransitions.tweenSpec<Float>(disableAnimations = false) is TweenSpec)
        assertTrue(AppTransitions.spatialSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppTransitions.effectsSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppMotion.fastSpatialSpec<Float>(disableAnimations = true) is SnapSpec)
        assertTrue(AppMotion.overscrollReboundSpec(disableAnimations = true) is SnapSpec)

        val snapScheme = AppMotion.motionScheme(disableAnimations = true)
        assertTrue(snapScheme.defaultSpatialSpec<Float>() is SnapSpec)
        assertTrue(snapScheme.fastSpatialSpec<Float>() is SnapSpec)
        assertTrue(snapScheme.slowSpatialSpec<Float>() is SnapSpec)
        assertTrue(snapScheme.defaultEffectsSpec<Float>() is SnapSpec)
        assertTrue(snapScheme.fastEffectsSpec<Float>() is SnapSpec)
        assertTrue(snapScheme.slowEffectsSpec<Float>() is SnapSpec)

        assertEquals(EnterTransition.None, AppTransitions.tabEnterTransition(disableAnimations = true, direction = 1))
        assertEquals(ExitTransition.None, AppTransitions.tabExitTransition(disableAnimations = true, direction = 1))
        assertEquals(EnterTransition.None, AppTransitions.screenEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.screenExitTransition(disableAnimations = true))
        assertEquals(EnterTransition.None, AppTransitions.forwardOpenEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.forwardOpenExitTransition(disableAnimations = true))
        assertEquals(EnterTransition.None, AppTransitions.popEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.popExitTransition(disableAnimations = true))
        assertEquals(EnterTransition.None, AppTransitions.minimalBackEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.minimalBackExitTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.tapBackExitTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppMotion.tapBackExitTransition(disableAnimations = true))
        assertEquals(EnterTransition.None, AppTransitions.navBarEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.navBarExitTransition(disableAnimations = true))
        assertEquals(EnterTransition.None, AppTransitions.navBarScrimEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.navBarScrimExitTransition(disableAnimations = true))

        val disabledForward = AppTransitions.sharedAxisXContentTransform(forward = true, disableAnimations = true)
        val disabledPop = AppTransitions.sharedAxisXContentTransform(forward = false, disableAnimations = true)
        val disabledBack = AppTransitions.minimalBackContentTransform(disableAnimations = true)
        assertEquals(EnterTransition.None, disabledForward.targetContentEnter)
        assertEquals(ExitTransition.None, disabledForward.initialContentExit)
        assertEquals(EnterTransition.None, disabledPop.targetContentEnter)
        assertEquals(ExitTransition.None, disabledPop.initialContentExit)
        assertEquals(EnterTransition.None, disabledBack.targetContentEnter)
        assertEquals(ExitTransition.None, disabledBack.initialContentExit)
    }

    @Test
    fun `enabled transitions implement Capy Reader Shared Axis X forward and pop specs`() {
        assertTrue(AppTransitions.spatialSpec<Float>(disableAnimations = false) is SpringSpec)
        assertTrue(AppTransitions.effectsSpec<Float>(disableAnimations = false) is SpringSpec)
        assertTrue(AppMotion.fastSpatialSpec<Float>(disableAnimations = false) is SpringSpec)
        assertTrue(AppMotion.overscrollReboundSpec(disableAnimations = false) is SpringSpec)

        assertEquals(300, AppMotion.SHARED_AXIS_X_DURATION_MS)
        assertEquals(0.35f, AppMotion.SHARED_AXIS_PROGRESS_THRESHOLD, 1e-6f)
        assertEquals(105, AppMotion.SHARED_AXIS_OUTGOING_MS)
        assertEquals(195, AppMotion.SHARED_AXIS_INCOMING_MS)
        assertEquals(0.10f, AppMotion.SHARED_AXIS_OFFSET_FACTOR, 1e-6f)

        val forwardEnter = AppTransitions.forwardOpenEnterTransition(disableAnimations = false)
        val forwardExit = AppTransitions.forwardOpenExitTransition(disableAnimations = false)
        val popEnter = AppTransitions.popEnterTransition(disableAnimations = false)
        val popExit = AppTransitions.popExitTransition(disableAnimations = false)
        val tapBackExit = AppTransitions.tapBackExitTransition(disableAnimations = false)
        val minimalEnter = AppTransitions.minimalBackEnterTransition(disableAnimations = false)
        val minimalExit = AppTransitions.minimalBackExitTransition(disableAnimations = false)

        assertEquals(AppMotion.sharedAxisXEnter(forward = true), forwardEnter)
        assertEquals(AppMotion.sharedAxisXExit(forward = true), forwardExit)
        assertEquals(AppMotion.sharedAxisXEnter(forward = false), popEnter)
        assertEquals(AppMotion.sharedAxisXExit(forward = false), popExit)
        assertEquals(forwardEnter, AppTransitions.screenEnterTransition(disableAnimations = false))
        assertEquals(popExit, AppTransitions.screenExitTransition(disableAnimations = false))
        assertEquals(popExit, tapBackExit)
        assertEquals(AppMotion.tapBackExitTransition(disableAnimations = false), tapBackExit)

        // Underlying parent stays opaque (no fadeIn/fadeOut on popEnter / forwardExit),
        // while top overlay transitions fade continuously (forwardEnter != popEnter, tapBackExit != popExit without fade).
        assertNotEquals(forwardEnter, popEnter)
        assertNotEquals(forwardExit, popExit)
        assertNotEquals(forwardEnter, minimalEnter)
        assertNotEquals(tapBackExit, minimalExit)
        assertNotEquals(EnterTransition.None, AppTransitions.tabEnterTransition(disableAnimations = false, direction = 1))
        assertNotEquals(ExitTransition.None, AppTransitions.tabExitTransition(disableAnimations = false, direction = -1))
        assertNotEquals(EnterTransition.None, AppTransitions.navBarEnterTransition(disableAnimations = false))
        assertNotEquals(ExitTransition.None, AppTransitions.navBarExitTransition(disableAnimations = false))
        assertNotEquals(EnterTransition.None, AppTransitions.navBarScrimEnterTransition(disableAnimations = false))
        assertNotEquals(ExitTransition.None, AppTransitions.navBarScrimExitTransition(disableAnimations = false))
    }
}
