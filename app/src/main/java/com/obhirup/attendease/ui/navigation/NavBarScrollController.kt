package com.obhirup.attendease.ui.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlin.math.abs

/**
 * Coordinates vertical-overflow-only auto-hide state for the floating pill navigation bar.
 *
 * Rules:
 * - Downward vertical scroll hides the nav bar only when the active screen actually overflows vertically.
 * - Upward vertical scroll reveals the nav bar.
 * - Horizontal swipes (e.g. weekday pagers) are ignored.
 * - Short / non-scrollable screens keep the nav bar pinned visible.
 * - Tab switches immediately reset the nav bar to visible.
 */
@Stable
class NavBarScrollController(
    initialVisible: Boolean = true,
    private val scrollThresholdPx: Float = 8f,
) {
    var isVisible: Boolean by mutableStateOf(initialVisible)
        private set

    private var accumulatedDy: Float = 0f

    fun onTabChanged() {
        accumulatedDy = 0f
        isVisible = true
    }

    fun onVerticalOverflowChanged(canScrollVertically: Boolean) {
        if (!canScrollVertically) {
            accumulatedDy = 0f
            isVisible = true
        }
    }

    fun onScrollDelta(
        dx: Float,
        dy: Float,
        canScrollVertically: Boolean,
    ) {
        if (!canScrollVertically) {
            if (!isVisible) {
                isVisible = true
            }
            accumulatedDy = 0f
            return
        }

        // Ignore horizontal swipes
        if (abs(dx) > abs(dy) || dy == 0f) {
            return
        }

        if (dy < 0f) {
            // Scrolling downward toward content below
            if (accumulatedDy > 0f) {
                accumulatedDy = 0f
            }
            accumulatedDy += dy
            if (accumulatedDy <= -scrollThresholdPx) {
                isVisible = false
            }
        } else {
            // Scrolling upward toward top
            if (accumulatedDy < 0f) {
                accumulatedDy = 0f
            }
            accumulatedDy += dy
            if (accumulatedDy >= scrollThresholdPx) {
                isVisible = true
            }
        }
    }

    fun createNestedScrollConnection(
        canScrollVertically: () -> Boolean,
    ): NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            val totalDx = consumed.x + available.x
            val totalDy = consumed.y + available.y
            if (abs(totalDx) > abs(totalDy) && abs(consumed.y) == 0f) {
                return Offset.Zero
            }
            if (consumed.y != 0f) {
                onScrollDelta(
                    dx = consumed.x,
                    dy = consumed.y,
                    canScrollVertically = canScrollVertically(),
                )
            }
            return Offset.Zero
        }
    }
}
