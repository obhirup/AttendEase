package com.obhirup.attendease

import com.obhirup.attendease.ui.navigation.DampedDragAnimation
import com.obhirup.attendease.ui.navigation.resolveCapsulePositionForDrag
import com.obhirup.attendease.ui.navigation.resolveTabIndexForDrag
import com.obhirup.attendease.ui.state.AppTab
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase12SmoothDragTest {

    @Test
    fun `rapid consecutive updateValue calls at 120Hz continuously advance capsule without stalling`() =
        runTest(UnconfinedTestDispatcher()) {
            var fakeUptimeMs = 1_000L
            val dragAnim = DampedDragAnimation(
                animationScope = backgroundScope,
                initialValue = 0f,
                valueRange = 0f..3f,
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                initialAnimationsEnabled = true,
                onDragStarted = {},
                onDragStopped = { _, _ -> },
                onDrag = { _, _, _ -> },
                uptimeMillisProvider = { fakeUptimeMs },
            )

            // Simulate 120Hz continuous swipe from Daily (0f) to Settings (3f) with zero pause/hold
            val steps = 120
            val observedMidValues = mutableListOf<Float>()
            for (i in 1..steps) {
                fakeUptimeMs += 8L // ~120Hz interval
                val target = (i.toFloat() / steps) * 3f
                dragAnim.updateValue(target)
                observedMidValues += dragAnim.value
            }

            // Mid-drag capsule must advance continuously on every frame rather than stalling until release
            assertTrue("Expected non-zero advancement by step 10", observedMidValues[9] > 0.1f)
            assertTrue("Expected monotonic advance across midpoint", observedMidValues[59] > observedMidValues[9])
            assertEquals(3f, dragAnim.value, 0.001f)

            // Out-of-bounds clamping and snap-to-slot stay strictly synchronized
            dragAnim.updateValue(4.5f)
            assertEquals(3f, dragAnim.value, 0.001f)
            dragAnim.animateToValue(3f)
            assertEquals(3f, dragAnim.value, 0.001f)

            // Reverse swipe from Settings (3f) back to Daily (0f) works with disableAnimations too
            dragAnim.animationsEnabled = false
            for (i in steps downTo 0 step 10) {
                dragAnim.updateValue((i.toFloat() / steps) * 3f)
            }
            assertEquals(0f, dragAnim.value, 0.001f)
        }

    @Test
    fun `out-of-bounds drag coordinates stay strictly matched between pill and all four tabs including Settings`() {
        val barWidthPx = 1008f
        val padPx = 12f
        val samples = listOf(-400f, 12f, 200f, 350f, 650f, 880f, 1500f)

        val expectedSlots = listOf(
            AppTab.DAILY.index,
            AppTab.DAILY.index,
            AppTab.DAILY.index,
            AppTab.ROUTINE.index,
            AppTab.DASHBOARD.index,
            AppTab.SETTINGS.index,
            AppTab.SETTINGS.index,
        )
        assertEquals(
            expectedSlots,
            samples.map { resolveTabIndexForDrag(it, barWidthPx, padPx, tabCount = 4) },
        )

        val capsulePositions = samples.map { resolveCapsulePositionForDrag(it, barWidthPx, padPx, tabCount = 4) }
        assertTrue(capsulePositions.all { it in 0f..3f })
        assertEquals(3f, capsulePositions.last(), 0.001f)
    }
}
