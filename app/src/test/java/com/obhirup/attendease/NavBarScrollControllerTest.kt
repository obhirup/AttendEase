package com.obhirup.attendease

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.obhirup.attendease.ui.navigation.NavBarScrollController
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavBarScrollControllerTest {

    @Test
    fun `downward scroll hides and upward scroll reveals only when vertically scrollable`() {
        val controller = NavBarScrollController(scrollThresholdPx = 8f)
        assertTrue(controller.isVisible)

        // Small jitter below threshold keeps bar visible
        controller.onScrollDelta(dx = 0f, dy = -4f, canScrollVertically = true)
        assertTrue(controller.isVisible)

        // Crossing downward threshold hides bar
        controller.onScrollDelta(dx = 0f, dy = -10f, canScrollVertically = true)
        assertFalse(controller.isVisible)

        // Small upward jitter doesn't prematurely reveal
        controller.onScrollDelta(dx = 0f, dy = 3f, canScrollVertically = true)
        assertFalse(controller.isVisible)

        // Crossing upward threshold reveals bar
        controller.onScrollDelta(dx = 0f, dy = 10f, canScrollVertically = true)
        assertTrue(controller.isVisible)
    }

    @Test
    fun `non-overflowing screen keeps nav bar pinned visible and restores visibility on shrink`() {
        val controller = NavBarScrollController(scrollThresholdPx = 8f)

        // Downward scroll when content does not overflow is ignored
        controller.onScrollDelta(dx = 0f, dy = -120f, canScrollVertically = false)
        assertTrue(controller.isVisible)

        // Hide while scrollable, then shrink content -> forced visible
        controller.onScrollDelta(dx = 0f, dy = -40f, canScrollVertically = true)
        assertFalse(controller.isVisible)

        controller.onVerticalOverflowChanged(canScrollVertically = false)
        assertTrue(controller.isVisible)
    }

    @Test
    fun `horizontal swipes are ignored and tab change resets nav bar to visible`() {
        val controller = NavBarScrollController(scrollThresholdPx = 8f)
        var scrollable = true
        val connection = controller.createNestedScrollConnection { scrollable }

        // Horizontal swipe (e.g. weekday pager) ignored even if small dy jitter exists
        connection.onPostScroll(
            consumed = Offset(x = -60f, y = -20f),
            available = Offset(x = -40f, y = 0f),
            source = NestedScrollSource.UserInput,
        )
        assertTrue(controller.isVisible)

        // Unconsumed downward drag (e.g. non-overflowing container) does not hide
        connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(x = 0f, y = -80f),
            source = NestedScrollSource.UserInput,
        )
        assertTrue(controller.isVisible)

        // Real vertical downward scroll hides nav bar
        connection.onPostScroll(
            consumed = Offset(x = 0f, y = -32f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertFalse(controller.isVisible)

        // Switching tab resets to visible
        controller.onTabChanged()
        assertTrue(controller.isVisible)
    }
}
