package com.obhirup.attendease

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.obhirup.attendease.ui.components.NoOpOverscrollFactory
import com.obhirup.attendease.ui.components.SpringOverscrollEffect
import com.obhirup.attendease.ui.components.SpringOverscrollFactory
import com.obhirup.attendease.ui.components.SpringOverscrollMath
import com.obhirup.attendease.ui.navigation.NavBarScrollController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SpringOverscrollTest {

    @Test
    fun `rubberBandOffset is zero at zero and preserves exact sign symmetry`() {
        val maxOffset = 180f
        assertEquals(0f, SpringOverscrollMath.rubberBandOffset(0f, maxOffset), 0f)
        assertEquals(0f, SpringOverscrollMath.inverseRubberBandOffset(0f, maxOffset), 0f)
        assertEquals(0f, SpringOverscrollMath.rubberBandOffset(Float.NaN, maxOffset), 0f)
        assertEquals(0f, SpringOverscrollMath.rubberBandOffset(50f, 0f), 0f)

        val samples = listOf(0.5f, 12f, 45f, 120f, 360f, 1500f, 10_000f)
        for (pull in samples) {
            val pos = SpringOverscrollMath.rubberBandOffset(pull, maxOffset)
            val neg = SpringOverscrollMath.rubberBandOffset(-pull, maxOffset)
            assertEquals(-pos, neg, 1e-5f)
            assertTrue(pos > 0f)
            assertTrue(neg < 0f)
        }
    }

    @Test
    fun `rubberBandOffset is strictly monotonic and asymptotically capped below maxOffset`() {
        val maxOffset = 180f
        var prev = 0f
        val pulls = listOf(1f, 5f, 15f, 40f, 90f, 180f, 360f, 720f, 2000f, 20_000f, 500_000f)
        for (pull in pulls) {
            val current = SpringOverscrollMath.rubberBandOffset(pull, maxOffset)
            assertTrue("Expected $current > $prev for pull=$pull", current > prev)
            assertTrue("Expected $current <= $maxOffset for pull=$pull", current <= maxOffset)
            prev = current
        }
        assertTrue(SpringOverscrollMath.rubberBandOffset(500_000f, maxOffset) > maxOffset * 0.99f)

        for (pull in listOf(5f, 30f, 120f, 400f)) {
            val visual = SpringOverscrollMath.rubberBandOffset(pull, maxOffset)
            val recovered = SpringOverscrollMath.inverseRubberBandOffset(visual, maxOffset)
            assertEquals(pull, recovered, 0.05f)
        }
    }

    @Test
    fun `horizontal scroll deltas and fling velocities pass through untouched`() = runTest {
        val effect = SpringOverscrollEffect(maxOverscrollPx = 180f)
        var forwardedScrollDelta = Offset.Zero

        val consumed = effect.applyToScroll(
            delta = Offset(x = -84f, y = 0f),
            source = NestedScrollSource.UserInput,
        ) { delta ->
            forwardedScrollDelta = delta
            Offset(x = -40f, y = 0f)
        }

        assertEquals(Offset(x = -84f, y = 0f), forwardedScrollDelta)
        assertEquals(Offset(x = -40f, y = 0f), consumed)
        assertEquals(0f, effect.visualOffsetPx, 0f)
        assertFalse(effect.isInProgress)

        var forwardedFlingVelocity = Velocity.Zero
        effect.applyToFling(Velocity(x = 2400f, y = 0f)) { vel ->
            forwardedFlingVelocity = vel
            vel
        }
        assertEquals(Velocity(x = 2400f, y = 0f), forwardedFlingVelocity)
        assertEquals(0f, effect.visualOffsetPx, 0f)
        assertFalse(effect.isInProgress)
    }

    @Test
    fun `vertical overscroll pull and unwind isolate Auto-Hide Navigation Bar from flicker`() {
        val navController = NavBarScrollController(scrollThresholdPx = 8f)
        val navConnection = navController.createNestedScrollConnection { true }
        val effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

        // Scroll down through real content -> hides nav bar
        effect.applyToScroll(
            delta = Offset(x = 0f, y = -60f),
            source = NestedScrollSource.UserInput,
        ) { delta ->
            navConnection.onPostScroll(consumed = delta, available = Offset.Zero, source = NestedScrollSource.UserInput)
            delta
        }
        assertFalse(navController.isVisible)
        assertEquals(0f, effect.visualOffsetPx, 0f)

        // Hit bottom edge and pull further upward into negative overscroll -> nav bar stays hidden
        effect.applyToScroll(
            delta = Offset(x = 0f, y = -90f),
            source = NestedScrollSource.UserInput,
        ) { delta ->
            navConnection.onPostScroll(consumed = Offset.Zero, available = delta, source = NestedScrollSource.UserInput)
            Offset.Zero
        }
        assertTrue(effect.visualOffsetPx < 0f)
        assertTrue(abs(effect.visualOffsetPx) < 180f)
        assertTrue(effect.isInProgress)
        assertFalse(navController.isVisible)

        // Pull back downward slightly while still in bottom overscroll -> unwinds overscroll without toggling nav bar
        effect.applyToScroll(
            delta = Offset(x = 0f, y = 45f),
            source = NestedScrollSource.UserInput,
        ) { delta ->
            navConnection.onPostScroll(consumed = delta, available = Offset.Zero, source = NestedScrollSource.UserInput)
            delta
        }
        assertTrue(effect.visualOffsetPx < 0f)
        assertFalse(navController.isVisible)
    }

    @Test
    fun `mid-page drag with subpixel rounding leftovers produces zero deflection`() = runTest {
        val effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

        // Simulate 60 mid-page UserInput scroll frames with <= 0.5f integer-rounding leftovers
        val frameDeltas = listOf(-12.4f, -15.3f, -8.5f, 10.45f, 14.2f, -20.49f)
        repeat(10) {
            for (dy in frameDeltas) {
                effect.applyToScroll(
                    delta = Offset(x = 0f, y = dy),
                    source = NestedScrollSource.UserInput,
                ) { requested ->
                    val rounded = kotlin.math.round(requested.y)
                    Offset(x = 0f, y = rounded)
                }
                assertEquals(0f, effect.visualOffsetPx, 0f)
                assertFalse(effect.isInProgress)
            }
        }

        // SideEffect ticks with any leftover outside an edge hit also never accumulate rawPullPx
        effect.applyToScroll(
            delta = Offset(x = 0f, y = -24f),
            source = NestedScrollSource.SideEffect,
        ) { Offset.Zero }
        assertEquals(0f, effect.visualOffsetPx, 0f)
        assertFalse(effect.isInProgress)
    }

    @Test
    fun `mid-page fling ending naturally with residual decay velocity produces zero deflection`() = runTest {
        val observedOffsets = mutableListOf<Float>()
        val testClock = SteppingMonotonicFrameClock { observedOffsets += 0f }
        withContext(testClock) {
            val effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

            // Simulate natural mid-page fling: SideEffect ticks all consumed cleanly, returns residual velocity
            effect.applyToFling(Velocity(x = 0f, y = -2200f)) { vel ->
                repeat(10) {
                    effect.applyToScroll(
                        delta = Offset(x = 0f, y = -32.3f),
                        source = NestedScrollSource.SideEffect,
                    ) { d ->
                        Offset(x = 0f, y = kotlin.math.round(d.y))
                    }
                }
                // Simulate residual non-zero unconsumed decay velocity with no edge hit
                Velocity(x = 0f, y = vel.y + 260f)
            }

            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
            assertTrue("No rebound frames should have been ticked", observedOffsets.isEmpty())
        }
    }

    @Test
    fun `interrupted or cancelled mid-page fling produces zero deflection`() = runTest {
        val observedOffsets = mutableListOf<Float>()
        val testClock = SteppingMonotonicFrameClock { observedOffsets += 0f }
        withContext(testClock) {
            val effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

            // Case 1: DefaultFlingBehavior catches CancellationException mid-page and returns instantaneous velocity
            effect.applyToFling(Velocity(x = 0f, y = -3000f)) { _ ->
                effect.applyToScroll(
                    delta = Offset(x = 0f, y = -40f),
                    source = NestedScrollSource.SideEffect,
                ) { d -> d }
                // Mid-fling cancellation returns partial consumed velocity, leaving huge remainingY
                Velocity(x = 0f, y = -1200f)
            }
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
            assertTrue(observedOffsets.isEmpty())

            // Case 2: CancellationException propagates directly out of performFling
            var caughtCancellation = false
            try {
                effect.applyToFling(Velocity(x = 0f, y = 2800f)) { _ ->
                    throw CancellationException("Interrupted mid-scroll")
                }
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
            assertTrue(caughtCancellation)
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
        }
    }

    @Test
    fun `rapid continuous alternating up and down drags and flings mid-page produce zero deflection`() = runTest {
        val observedOffsets = mutableListOf<Float>()
        lateinit var effect: SpringOverscrollEffect
        val testClock = SteppingMonotonicFrameClock { observedOffsets += effect.visualOffsetPx }
        withContext(testClock) {
            effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

            repeat(12) { cycle ->
                val dir = if (cycle % 2 == 0) -1f else 1f
                // Rapid UserInput drag including partial-consumption frames where consumed > 0.5f and leftover > 0.5f
                effect.applyToScroll(
                    delta = Offset(x = 0f, y = dir * 24f),
                    source = NestedScrollSource.UserInput,
                ) { Offset(x = 0f, y = dir * 18f) }
                assertEquals(0f, effect.visualOffsetPx, 0f)

                effect.applyToScroll(
                    delta = Offset(x = 0f, y = dir * 32.4f),
                    source = NestedScrollSource.UserInput,
                ) { Offset(x = 0f, y = dir * 32f) }
                assertEquals(0f, effect.visualOffsetPx, 0f)

                // Mid-page fling interrupted by UserInput (even if a SideEffect tick had partial leftover)
                effect.applyToFling(Velocity(x = 0f, y = dir * 2800f)) {
                    effect.applyToScroll(
                        delta = Offset(x = 0f, y = dir * 40f),
                        source = NestedScrollSource.SideEffect,
                    ) { Offset(x = 0f, y = dir * 20f) }
                    // User grabs and reverses mid-fling
                    effect.applyToScroll(
                        delta = Offset(x = 0f, y = -dir * 16f),
                        source = NestedScrollSource.UserInput,
                    ) { d -> d }
                    // DefaultFlingBehavior catches CancellationException and returns partial consumed velocity
                    Velocity(x = 0f, y = dir * 1100f)
                }
                assertEquals(0f, effect.visualOffsetPx, 0f)
                assertFalse(effect.isInProgress)
            }
            assertTrue("Expected zero rebound frames during rapid mid-page reversal", observedOffsets.isEmpty())
        }
    }

    @Test
    fun `overlapping applyToFling calls preserve generation isolation with zero mid-page deflection`() = runTest {
        var maxPositiveSeen = 0f
        lateinit var effect: SpringOverscrollEffect
        val testClock = SteppingMonotonicFrameClock {
            if (effect.visualOffsetPx > maxPositiveSeen) maxPositiveSeen = effect.visualOffsetPx
        }
        withContext(testClock) {
            effect = SpringOverscrollEffect(maxOverscrollPx = 180f)
            val firstFlingGate = CompletableDeferred<Unit>()

            // Fling 1 starts mid-page and suspends before resuming with stale residual velocity
            val fling1 = launch {
                effect.applyToFling(Velocity(x = 0f, y = -2600f)) {
                    firstFlingGate.await()
                    Velocity(x = 0f, y = -1000f)
                }
            }

            // Fling 2 starts overlapping in mid-page -> both must leave visualOffsetPx strictly at 0f
            val fling2 = launch {
                effect.applyToFling(Velocity(x = 0f, y = 2200f)) {
                    effect.applyToScroll(
                        delta = Offset(x = 0f, y = 30f),
                        source = NestedScrollSource.SideEffect,
                    ) { d -> d }
                    Velocity(x = 0f, y = 1800f)
                }
            }
            fling2.join()
            firstFlingGate.complete(Unit)
            fling1.join()

            assertEquals(0f, maxPositiveSeen, 0f)
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
        }
    }

    @Test
    fun `releasing an edge pull while flicking back into the list scrolls normally with zero bounce`() = runTest {
        val observedFrames = mutableListOf<Float>()
        lateinit var effect: SpringOverscrollEffect
        val testClock = SteppingMonotonicFrameClock { observedFrames += effect.visualOffsetPx }
        withContext(testClock) {
            effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

            // Pull down past top edge
            effect.applyToScroll(
                delta = Offset(x = 0f, y = 100f),
                source = NestedScrollSource.UserInput,
            ) { Offset.Zero }
            assertTrue(effect.visualOffsetPx > 0f)

            // Flick back down into the list (negative velocity opposite to positive top pull)
            var flingVelocityReceived = Velocity.Zero
            effect.applyToFling(Velocity(x = 0f, y = -1900f)) { vel ->
                flingVelocityReceived = vel
                vel
            }

            assertEquals(Velocity(x = 0f, y = -1900f), flingVelocityReceived)
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
            assertTrue("Expected zero spring bounce frames when flicking back into list", observedFrames.isEmpty())
        }
    }

    @Test
    fun `genuine top and bottom edge-hit flings produce damped velocity-seeded bounce and settle to zero`() = runTest {
        var maxPositiveSeen = 0f
        var maxNegativeSeen = 0f
        lateinit var effect: SpringOverscrollEffect
        val testClock = SteppingMonotonicFrameClock {
            val v = effect.visualOffsetPx
            if (v > maxPositiveSeen) maxPositiveSeen = v
            if (v < maxNegativeSeen) maxNegativeSeen = v
        }
        withContext(testClock) {
            effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

            // Genuine top-edge fling impact (exact edge-reaching frame partially consumed + blocked)
            effect.applyToFling(Velocity(x = 0f, y = 2600f)) {
                effect.applyToScroll(
                    delta = Offset(x = 0f, y = 44f),
                    source = NestedScrollSource.SideEffect,
                ) { Offset(x = 0f, y = 12f) }
                Velocity(x = 0f, y = 400f)
            }
            assertTrue("Expected positive top-edge bounce, got $maxPositiveSeen", maxPositiveSeen in 1f..180f)
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)

            // Genuine bottom-edge fling impact (-y blocked at bottom)
            effect.applyToFling(Velocity(x = 0f, y = -2600f)) {
                effect.applyToScroll(
                    delta = Offset(x = 0f, y = -24f),
                    source = NestedScrollSource.SideEffect,
                ) { Offset.Zero }
                Velocity(x = 0f, y = -400f)
            }
            assertTrue("Expected negative bottom-edge bounce, got $maxNegativeSeen", maxNegativeSeen in -180f..-1f)
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
        }
    }

    @Test
    fun `genuine top and bottom edge user over-drag and release produce damped bounce and settle to zero`() = runTest {
        lateinit var effect: SpringOverscrollEffect
        val frames = mutableListOf<Float>()
        val testClock = SteppingMonotonicFrameClock { frames += effect.visualOffsetPx }
        withContext(testClock) {
            effect = SpringOverscrollEffect(maxOverscrollPx = 180f)

            // Top edge user over-drag and release
            effect.applyToScroll(
                delta = Offset(x = 0f, y = 120f),
                source = NestedScrollSource.UserInput,
            ) { Offset.Zero }
            assertTrue(effect.visualOffsetPx > 0f)
            effect.applyToFling(Velocity.Zero) { Velocity.Zero }
            assertTrue(frames.isNotEmpty())
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)

            // Bottom edge user over-drag and release
            frames.clear()
            effect.applyToScroll(
                delta = Offset(x = 0f, y = -120f),
                source = NestedScrollSource.UserInput,
            ) { Offset.Zero }
            assertTrue(effect.visualOffsetPx < 0f)
            effect.applyToFling(Velocity.Zero) { Velocity.Zero }
            assertTrue(frames.isNotEmpty())
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
        }
    }

    @Test
    fun `active mid-page scroll clears stale rebound offset immediately`() = runTest {
        lateinit var effect: SpringOverscrollEffect
        val clock = object : MonotonicFrameClock {
            private var t = 0L
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                t += 16_666_667L
                // While rebound is mid-flight at non-zero offset, simulate a normal mid-page scroll
                if (effect.visualOffsetPx > 5f) {
                    effect.applyToScroll(
                        delta = Offset(x = 0f, y = -20f),
                        source = NestedScrollSource.SideEffect,
                    ) { d -> d }
                }
                return onFrame(t)
            }
        }
        withContext(clock) {
            effect = SpringOverscrollEffect(maxOverscrollPx = 180f)
            effect.applyToScroll(
                delta = Offset(x = 0f, y = 120f),
                source = NestedScrollSource.UserInput,
            ) { Offset.Zero }
            assertTrue(effect.visualOffsetPx > 5f)

            val job = launch { effect.applyToFling(Velocity.Zero) { Velocity.Zero } }
            job.join()
            assertEquals(0f, effect.visualOffsetPx, 0f)
            assertFalse(effect.isInProgress)
        }
    }

    @Test
    fun `NoOpOverscrollFactory and SpringOverscrollFactory equality behave cleanly`() = runTest {
        val noOp = NoOpOverscrollFactory.createOverscrollEffect()
        val forwarded = noOp.applyToScroll(Offset(10f, 50f), NestedScrollSource.UserInput) { Offset(10f, 0f) }
        assertEquals(Offset(10f, 0f), forwarded)
        assertFalse(noOp.isInProgress)

        var flingSeen = Velocity.Zero
        noOp.applyToFling(Velocity(0f, 1500f)) { v ->
            flingSeen = v
            Velocity.Zero
        }
        assertEquals(Velocity(0f, 1500f), flingSeen)

        val f1 = SpringOverscrollFactory(maxOverscrollPx = 180f)
        val f2 = SpringOverscrollFactory(maxOverscrollPx = 180f)
        val f3 = SpringOverscrollFactory(maxOverscrollPx = 200f)
        assertEquals(f1, f2)
        assertEquals(f1.hashCode(), f2.hashCode())
        assertNotEquals(f1, f3)
    }

    private class SteppingMonotonicFrameClock(
        private val onFrame: () -> Unit = {},
    ) : MonotonicFrameClock {
        private var frameTimeNanos: Long = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            frameTimeNanos += 16_666_667L
            this.onFrame()
            return onFrame(frameTimeNanos)
        }
    }
}
