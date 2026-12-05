package com.obhirup.attendease

import androidx.compose.foundation.pager.PagerState
import com.obhirup.attendease.ui.navigation.NavBarScrollController
import com.obhirup.attendease.ui.navigation.clampDragPageFraction
import com.obhirup.attendease.ui.navigation.resolveAbsolutePointerPageFraction
import com.obhirup.attendease.ui.navigation.resolveClampedPagerFraction
import com.obhirup.attendease.ui.navigation.resolveTargetPageForRelease
import com.obhirup.attendease.ui.navigation.stepCatchUpPageFraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavPagerSyncTest {

    @Test
    fun `resolveAbsolutePointerPageFraction maps slot centers cleanly, clamps edges, and mirrors RTL`() {
        val tabWidth = 90f
        val tabsCount = 4

        // Slot centers map exactly to 0f, 1f, 2f, 3f in LTR
        assertEquals(0f, resolveAbsolutePointerPageFraction(45f, tabWidth, tabsCount, isRtl = false), 0.001f)
        assertEquals(1f, resolveAbsolutePointerPageFraction(135f, tabWidth, tabsCount, isRtl = false), 0.001f)
        assertEquals(2f, resolveAbsolutePointerPageFraction(225f, tabWidth, tabsCount, isRtl = false), 0.001f)
        assertEquals(3f, resolveAbsolutePointerPageFraction(315f, tabWidth, tabsCount, isRtl = false), 0.001f)

        // Halfway between slot 1 and slot 2 maps to 1.5f
        assertEquals(1.5f, resolveAbsolutePointerPageFraction(180f, tabWidth, tabsCount, isRtl = false), 0.001f)

        // Left and right outer edges clamp cleanly within 0f..3f
        assertEquals(0f, resolveAbsolutePointerPageFraction(0f, tabWidth, tabsCount, isRtl = false), 0f)
        assertEquals(0f, resolveAbsolutePointerPageFraction(-40f, tabWidth, tabsCount, isRtl = false), 0f)
        assertEquals(3f, resolveAbsolutePointerPageFraction(360f, tabWidth, tabsCount, isRtl = false), 0f)
        assertEquals(3f, resolveAbsolutePointerPageFraction(500f, tabWidth, tabsCount, isRtl = false), 0f)

        // Optional horizontal padding shifts usable track uniformly
        assertEquals(
            0f,
            resolveAbsolutePointerPageFraction(45f + 12f, tabWidth, tabsCount, isRtl = false, horizontalPaddingPx = 12f),
            0.001f,
        )
        assertEquals(
            3f,
            resolveAbsolutePointerPageFraction(315f + 12f, tabWidth, tabsCount, isRtl = false, horizontalPaddingPx = 12f),
            0.001f,
        )

        // RTL mirrors slot centers symmetrically
        assertEquals(3f, resolveAbsolutePointerPageFraction(45f, tabWidth, tabsCount, isRtl = true), 0.001f)
        assertEquals(2f, resolveAbsolutePointerPageFraction(135f, tabWidth, tabsCount, isRtl = true), 0.001f)
        assertEquals(1f, resolveAbsolutePointerPageFraction(225f, tabWidth, tabsCount, isRtl = true), 0.001f)
        assertEquals(0f, resolveAbsolutePointerPageFraction(315f, tabWidth, tabsCount, isRtl = true), 0.001f)

        // Invalid inputs fail safely to 0f
        assertEquals(0f, resolveAbsolutePointerPageFraction(Float.NaN, tabWidth, tabsCount, isRtl = false), 0f)
        assertEquals(0f, resolveAbsolutePointerPageFraction(100f, 0f, tabsCount, isRtl = false), 0f)
        assertEquals(0f, resolveAbsolutePointerPageFraction(100f, tabWidth, tabsCount = 1, isRtl = false), 0f)
    }

    @Test
    fun `stepCatchUpPageFraction glides monotonically toward pointer fraction and snaps immediately in Focus Mode`() {
        var current = 0f
        val target = 3f
        val dt = 1f / 120f

        var prev = current
        repeat(45) {
            current = stepCatchUpPageFraction(
                currentFraction = current,
                targetFraction = target,
                deltaTimeSeconds = dt,
                instant = false,
            )
            assertTrue("Catch-up should advance monotonically without overshooting", current >= prev && current <= target)
            prev = current
        }
        assertEquals(target, current, 0.01f)

        // Focus Mode (instant = true) snaps immediately to target fraction in one step
        assertEquals(
            2.6f,
            stepCatchUpPageFraction(
                currentFraction = 0.2f,
                targetFraction = 2.6f,
                deltaTimeSeconds = dt,
                instant = true,
            ),
            0f,
        )
    }

    @Test
    fun `clampDragPageFraction maps dx per slotWidth 1 to 1 and clamps within 0 to 3`() {
        val slotWidth = 90f
        var fraction = 0f

        // 120Hz-style incremental drag across all 3 intervals (0f -> 3f)
        val totalDx = slotWidth * 3f
        val steps = 120
        val stepDx = totalDx / steps
        for (i in 1..steps) {
            fraction = clampDragPageFraction(
                currentFraction = fraction,
                deltaPx = stepDx,
                slotWidthPx = slotWidth,
                tabCount = 4,
            )
            assertTrue(fraction in 0f..3f)
        }
        assertEquals(3f, fraction, 0.001f)

        // Over-dragging past right edge remains clamped at 3f
        assertEquals(
            3f,
            clampDragPageFraction(fraction, deltaPx = 500f, slotWidthPx = slotWidth, tabCount = 4),
            0f,
        )

        // Over-dragging past left edge clamps at 0f
        assertEquals(
            0f,
            clampDragPageFraction(0.25f, deltaPx = -200f, slotWidthPx = slotWidth, tabCount = 4),
            0f,
        )

        // RTL reverses horizontal drag direction symmetrically
        assertEquals(
            1.5f,
            clampDragPageFraction(1f, deltaPx = -45f, slotWidthPx = slotWidth, tabCount = 4, isLtr = false),
            0.001f,
        )
        assertEquals(
            0.5f,
            clampDragPageFraction(1f, deltaPx = 45f, slotWidthPx = slotWidth, tabCount = 4, isLtr = false),
            0.001f,
        )

        // Invalid / non-finite inputs preserve safe bounds
        assertEquals(1.2f, clampDragPageFraction(1.2f, deltaPx = Float.NaN, slotWidthPx = slotWidth, tabCount = 4), 0f)
        assertEquals(1.2f, clampDragPageFraction(1.2f, deltaPx = 30f, slotWidthPx = 0f, tabCount = 4), 0f)
        assertEquals(0f, clampDragPageFraction(2f, deltaPx = 30f, slotWidthPx = slotWidth, tabCount = 1), 0f)
    }

    @Test
    fun `resolveClampedPagerFraction clamps pager position + offset fraction cleanly`() {
        assertEquals(0f, resolveClampedPagerFraction(0, -0.35f, tabCount = 4), 0f)
        assertEquals(1.42f, resolveClampedPagerFraction(1, 0.42f, tabCount = 4), 0.001f)
        assertEquals(1.75f, resolveClampedPagerFraction(2, -0.25f, tabCount = 4), 0.001f)
        assertEquals(3f, resolveClampedPagerFraction(3, 0.45f, tabCount = 4), 0f)
        assertEquals(0f, resolveClampedPagerFraction(1, Float.NaN, tabCount = 4), 0f)
        assertEquals(0f, resolveClampedPagerFraction(0, 0.5f, tabCount = 1), 0f)

        val pagerState = PagerState(currentPage = 2, currentPageOffsetFraction = -0.3f) { 4 }
        assertEquals(
            1.7f,
            resolveClampedPagerFraction(
                currentPage = pagerState.currentPage,
                currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                tabCount = 4,
            ),
            0.001f,
        )
    }

    @Test
    fun `resolveTargetPageForRelease handles slow settle, directional flicks, multi-slot flings, and RTL`() {
        val slotWidth = 100f

        // Slow release rounds to nearest slot
        assertEquals(0, resolveTargetPageForRelease(0.42f, velocityPxPerSec = 40f, slotWidthPx = slotWidth, tabCount = 4))
        assertEquals(1, resolveTargetPageForRelease(0.58f, velocityPxPerSec = 40f, slotWidthPx = slotWidth, tabCount = 4))
        assertEquals(2, resolveTargetPageForRelease(2.35f, velocityPxPerSec = -80f, slotWidthPx = slotWidth, tabCount = 4))

        // Deliberate rightward flick from early fraction advances to next slot
        assertEquals(1, resolveTargetPageForRelease(0.14f, velocityPxPerSec = 320f, slotWidthPx = slotWidth, tabCount = 4))

        // Deliberate leftward flick retreats to previous slot
        assertEquals(1, resolveTargetPageForRelease(1.86f, velocityPxPerSec = -320f, slotWidthPx = slotWidth, tabCount = 4))

        // High-velocity flick projects cleanly across multiple tabs while clamped within 0..3
        assertEquals(3, resolveTargetPageForRelease(0.4f, velocityPxPerSec = 2600f, slotWidthPx = slotWidth, tabCount = 4))
        assertEquals(0, resolveTargetPageForRelease(2.6f, velocityPxPerSec = -2600f, slotWidthPx = slotWidth, tabCount = 4))

        // Edge flicks clamp safely
        assertEquals(0, resolveTargetPageForRelease(0f, velocityPxPerSec = -500f, slotWidthPx = slotWidth, tabCount = 4))
        assertEquals(3, resolveTargetPageForRelease(3f, velocityPxPerSec = 500f, slotWidthPx = slotWidth, tabCount = 4))

        // RTL mirrors flick velocity sign cleanly
        assertEquals(
            2,
            resolveTargetPageForRelease(1.15f, velocityPxPerSec = -350f, slotWidthPx = slotWidth, tabCount = 4, isLtr = false),
        )
        assertEquals(
            1,
            resolveTargetPageForRelease(1.85f, velocityPxPerSec = 350f, slotWidthPx = slotWidth, tabCount = 4, isLtr = false),
        )
    }

    @Test
    fun `switching tabs while Auto-Hide Navigation Bar is tucked away reveals the nav bar`() {
        val controller = NavBarScrollController(scrollThresholdPx = 8f)
        controller.onScrollDelta(dx = 0f, dy = -40f, canScrollVertically = true)
        assertFalse(controller.isVisible)

        // Switching tabs resets accumulated scroll and reveals the nav bar
        controller.onTabChanged()
        assertTrue(controller.isVisible)
    }
}
