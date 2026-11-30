package com.obhirup.attendease

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import com.obhirup.attendease.ui.components.AppTransitions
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

        assertEquals(EnterTransition.None, AppTransitions.tabEnterTransition(disableAnimations = true, direction = 1))
        assertEquals(ExitTransition.None, AppTransitions.tabExitTransition(disableAnimations = true, direction = 1))
        assertEquals(EnterTransition.None, AppTransitions.screenEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.screenExitTransition(disableAnimations = true))
        assertEquals(EnterTransition.None, AppTransitions.navBarEnterTransition(disableAnimations = true))
        assertEquals(ExitTransition.None, AppTransitions.navBarExitTransition(disableAnimations = true))
    }

    @Test
    fun `enabled animations return animated enter and exit transitions`() {
        assertNotEquals(EnterTransition.None, AppTransitions.tabEnterTransition(disableAnimations = false, direction = 1))
        assertNotEquals(ExitTransition.None, AppTransitions.tabExitTransition(disableAnimations = false, direction = -1))
        assertNotEquals(EnterTransition.None, AppTransitions.screenEnterTransition(disableAnimations = false))
        assertNotEquals(ExitTransition.None, AppTransitions.screenExitTransition(disableAnimations = false))
        assertNotEquals(EnterTransition.None, AppTransitions.navBarEnterTransition(disableAnimations = false))
        assertNotEquals(ExitTransition.None, AppTransitions.navBarExitTransition(disableAnimations = false))
    }
}
