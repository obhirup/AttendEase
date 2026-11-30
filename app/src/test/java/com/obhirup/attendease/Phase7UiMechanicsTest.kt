package com.obhirup.attendease

import androidx.compose.ui.unit.dp
import com.obhirup.attendease.domain.WeekdayLabels
import com.obhirup.attendease.ui.components.CollapsingHeaderState
import com.obhirup.attendease.ui.components.GradientAppBarCollapseDelta
import com.obhirup.attendease.ui.components.GradientAppBarCollapsedHeight
import com.obhirup.attendease.ui.components.GradientAppBarExpandedHeight
import com.obhirup.attendease.ui.components.PopupBlurController
import com.obhirup.attendease.ui.components.resolveCashewExpandedHeight
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase7UiMechanicsTest {

    @Test
    fun `weekday short labels use Mon Tue Wed Thurs Fri Sat Sun in ISO order`() {
        assertEquals(
            listOf("Mon", "Tue", "Wed", "Thurs", "Fri", "Sat", "Sun"),
            WeekdayLabels.ShortNames,
        )
        assertEquals(
            listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thurs", 5 to "Fri", 6 to "Sat", 7 to "Sun"),
            WeekdayLabels.ShortDayEntries,
        )
        assertEquals("Thursday", WeekdayLabels.fullNameFor(4))
        assertEquals("Monday", WeekdayLabels.fullNameFor(1))
    }

    @Test
    fun `popup blur controller reference counts nested dialogs and ignores stale releases`() {
        val controller = PopupBlurController()
        assertFalse(controller.isBlurred)
        assertEquals(0, controller.activePopupCount)

        val outerToken = controller.acquire()
        assertTrue(controller.isBlurred)
        assertEquals(1, controller.activePopupCount)

        // Nested child dialog/dropdown keeps background blur active even when inner closes first
        val innerToken = controller.acquire()
        assertTrue(controller.isBlurred)
        assertEquals(2, controller.activePopupCount)

        controller.release(innerToken)
        assertTrue(controller.isBlurred)
        assertEquals(1, controller.activePopupCount)

        // Duplicate release of same token must not decrement parent popup
        controller.release(innerToken)
        assertTrue(controller.isBlurred)
        assertEquals(1, controller.activePopupCount)

        controller.release(outerToken)
        assertFalse(controller.isBlurred)
        assertEquals(0, controller.activePopupCount)

        controller.acquire()
        controller.acquire()
        controller.clear()
        assertFalse(controller.isBlurred)
        assertEquals(0, controller.activePopupCount)
    }

    @Test
    fun `cashew expanded header proportions scale monotonically from viewport height`() {
        assertEquals(58.dp, GradientAppBarCollapsedHeight)
        assertEquals(180.dp, GradientAppBarExpandedHeight)
        assertEquals(122.dp, GradientAppBarCollapseDelta)

        val smallPhone = resolveCashewExpandedHeight(screenHeightDp = 620)
        val mediumPhone = resolveCashewExpandedHeight(screenHeightDp = 750)
        val tallPhone = resolveCashewExpandedHeight(screenHeightDp = 880)

        assertEquals(132.dp, smallPhone)
        assertTrue(mediumPhone > smallPhone && mediumPhone < tallPhone)
        assertEquals(184.dp, tallPhone)

        val compactMedium = resolveCashewExpandedHeight(screenHeightDp = 750, compact = true)
        assertTrue(compactMedium < mediumPhone)
        assertTrue(compactMedium >= 112.dp && compactMedium <= 140.dp)
    }

    @Test
    fun `tall cashew header state supports smooth collapse expand and focus instant settle`() = runTest {
        val state = CollapsingHeaderState(maxCollapseOffsetPx = 366f)
        assertEquals(0f, state.collapseFraction, 0.001f)

        state.consumePreScrollDelta(dy = -183f, canScrollVertically = true)
        assertEquals(0.5f, state.collapseFraction, 0.001f)

        state.settleIfNeeded(focusMode = true)
        assertEquals(1f, state.collapseFraction, 0.001f)

        state.consumePostScrollAvailable(availableDy = 240f)
        assertTrue(state.collapseFraction < 0.4f)
        state.settleIfNeeded(focusMode = true)
        assertEquals(0f, state.collapseFraction, 0.001f)
    }
}
