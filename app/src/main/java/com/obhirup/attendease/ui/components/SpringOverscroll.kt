package com.obhirup.attendease.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import com.obhirup.attendease.ui.theme.AppMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Pure rubber-band math for vertical overscroll resistance and mid-rebound catch recovery.
 */
object SpringOverscrollMath {
    const val DEFAULT_INITIAL_SLOPE: Float = 0.70f

    /**
     * Maps raw unresisted pull distance [rawPullPx] into a smooth asymptotic visual offset bounded
     * strictly within `(-maxOverscrollPx, +maxOverscrollPx)`.
     */
    fun rubberBandOffset(
        rawPullPx: Float,
        maxOverscrollPx: Float,
        initialSlope: Float = DEFAULT_INITIAL_SLOPE,
    ): Float {
        if (rawPullPx == 0f || !rawPullPx.isFinite() || maxOverscrollPx <= 0f || initialSlope <= 0f) {
            return 0f
        }
        val absScaled = initialSlope * abs(rawPullPx)
        if (!absScaled.isFinite()) {
            return sign(rawPullPx) * maxOverscrollPx
        }
        val ratio = absScaled / (maxOverscrollPx + absScaled)
        return sign(rawPullPx) * (maxOverscrollPx * ratio)
    }

    /**
     * Exact inverse of [rubberBandOffset] used to seed raw pull when catching a rebounding list
     * mid-flight without visual discontinuity.
     */
    fun inverseRubberBandOffset(
        visualOffsetPx: Float,
        maxOverscrollPx: Float,
        initialSlope: Float = DEFAULT_INITIAL_SLOPE,
    ): Float {
        if (visualOffsetPx == 0f || !visualOffsetPx.isFinite() || maxOverscrollPx <= 0f || initialSlope <= 0f) {
            return 0f
        }
        val clampedAbs = abs(visualOffsetPx).coerceAtMost(maxOverscrollPx * 0.995f)
        val rawAbs = (maxOverscrollPx * clampedAbs) / (initialSlope * (maxOverscrollPx - clampedAbs))
        return sign(visualOffsetPx) * rawAbs
    }
}

/**
 * No-op [OverscrollEffect] used when `disableAnimations` is active.
 */
class NoOpOverscrollEffect : OverscrollEffect {
    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset = performScroll(delta)

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        performFling(velocity)
    }

    override val isInProgress: Boolean = false
}

/**
 * No-op [OverscrollFactory] provided via `LocalOverscrollFactory` when `disableAnimations == true`.
 */
object NoOpOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = NoOpOverscrollEffect()

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = javaClass.hashCode()
}

/**
 * Vertical-only spring overscroll effect using asymptotic rubber-band resistance on over-drag and
 * velocity-seeded spring rebound (`dampingRatio = 0.75f`) on release/fling.
 *
 * - Visual offset is applied strictly via `placeWithLayer { translationY = ... }` in the render
 *   phase (zero relayout).
 * - All horizontal scroll deltas and horizontal fling velocities pass through untouched so
 *   horizontal containers (`AttendanceHeatmap`, `HorizontalPager`) remain completely unaffected.
 * - Existing vertical overscroll is unwound before calling [performScroll] so `NavBarScrollController`
 *   never sees spurious opposite-direction scroll deltas during pull-back or spring rebound.
 */
@Stable
class SpringOverscrollEffect(
    private val maxOverscrollPx: Float,
    private val initialSlope: Float = SpringOverscrollMath.DEFAULT_INITIAL_SLOPE,
    private val reboundDampingRatio: Float = AppMotion.OVERSCROLL_REBOUND_DAMPING_RATIO,
    private val reboundStiffness: Float = AppMotion.OVERSCROLL_REBOUND_STIFFNESS,
) : OverscrollEffect {

    var visualOffsetPx: Float by mutableFloatStateOf(0f)
        private set

    private var rawPullPx: Float = 0f
    private var reboundJob: Job? = null
    private var reboundGeneration: Long = 0L
    private var flingGeneration: Long = 0L
    private var activeFlingGeneration: Long = 0L
    private var flingEdgeHitDirection: Int = 0
    private var flingInterruptedByUserInput: Boolean = false

    private val maxRawPullPx: Float = (maxOverscrollPx * MAX_RAW_PULL_MULTIPLIER).coerceAtLeast(0f)
    private val maxReboundVelocityPxPerSec: Float =
        (maxOverscrollPx * MAX_REBOUND_VELOCITY_MULTIPLIER).coerceAtLeast(0f)

    override val isInProgress: Boolean
        get() = abs(visualOffsetPx) > SETTLE_EPSILON_PX || reboundJob?.isActive == true

    private fun invalidateReboundJob() {
        reboundGeneration += 1L
        reboundJob?.cancel()
        reboundJob = null
    }

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(
            measurable: Measurable,
            constraints: Constraints,
        ): MeasureResult {
            val placeable = measurable.measure(constraints)
            return layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    translationY = visualOffsetPx
                }
            }
        }

        override fun onDetach() {
            invalidateReboundJob()
            flingGeneration += 1L
            activeFlingGeneration = 0L
            flingEdgeHitDirection = 0
            flingInterruptedByUserInput = false
            rawPullPx = 0f
            visualOffsetPx = 0f
        }
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (maxOverscrollPx <= 0f) {
            return performScroll(delta)
        }

        if (source == NestedScrollSource.UserInput && activeFlingGeneration != 0L) {
            flingInterruptedByUserInput = true
            flingEdgeHitDirection = 0
        }

        // Fast path: horizontal-only movement while at rest passes through completely untouched.
        if (delta.y == 0f &&
            abs(rawPullPx) <= SETTLE_EPSILON_PX &&
            abs(visualOffsetPx) <= SETTLE_EPSILON_PX &&
            reboundJob?.isActive != true
        ) {
            return performScroll(delta)
        }

        // Catch mid-rebound: cancel active spring and preserve visual offset seamlessly.
        if (source == NestedScrollSource.UserInput && reboundJob != null) {
            invalidateReboundJob()
            rawPullPx = SpringOverscrollMath.inverseRubberBandOffset(
                visualOffsetPx = visualOffsetPx,
                maxOverscrollPx = maxOverscrollPx,
                initialSlope = initialSlope,
            ).coerceIn(-maxRawPullPx, maxRawPullPx)
        }

        var consumedByOverscrollY = 0f
        if (source == NestedScrollSource.UserInput &&
            rawPullPx != 0f &&
            delta.y != 0f &&
            sign(delta.y) != sign(rawPullPx)
        ) {
            val nextRaw = rawPullPx + delta.y
            if (sign(nextRaw) != sign(rawPullPx)) {
                consumedByOverscrollY = -rawPullPx
                rawPullPx = 0f
            } else {
                consumedByOverscrollY = delta.y
                rawPullPx = nextRaw
            }
            visualOffsetPx = SpringOverscrollMath.rubberBandOffset(
                rawPullPx = rawPullPx,
                maxOverscrollPx = maxOverscrollPx,
                initialSlope = initialSlope,
            )
        }

        val deltaForScroll = Offset(
            x = delta.x,
            y = delta.y - consumedByOverscrollY,
        )
        val consumedByScroll = performScroll(deltaForScroll)
        val leftoverY = deltaForScroll.y - consumedByScroll.y
        val scrolledVertically = abs(consumedByScroll.y) > OVERDRAG_SLOP_PX

        // Normal mid-page scrolling clears any lingering rebound offset so it never rides along.
        if (scrolledVertically &&
            rawPullPx == 0f &&
            (reboundJob?.isActive == true || visualOffsetPx != 0f)
        ) {
            invalidateReboundJob()
            visualOffsetPx = 0f
        }

        var absorbedOverdragY = 0f
        if (source == NestedScrollSource.UserInput) {
            // Never initiate overscroll on a frame where the container actively scrolled.
            val canAccumulateOverdrag = rawPullPx != 0f || !scrolledVertically
            if (canAccumulateOverdrag && abs(leftoverY) > OVERDRAG_SLOP_PX) {
                rawPullPx = (rawPullPx + leftoverY).coerceIn(-maxRawPullPx, maxRawPullPx)
                visualOffsetPx = SpringOverscrollMath.rubberBandOffset(
                    rawPullPx = rawPullPx,
                    maxOverscrollPx = maxOverscrollPx,
                    initialSlope = initialSlope,
                )
                absorbedOverdragY = leftoverY
            } else if (scrolledVertically &&
                abs(leftoverY) <= OVERDRAG_SLOP_PX &&
                (rawPullPx != 0f || visualOffsetPx != 0f)
            ) {
                invalidateReboundJob()
                rawPullPx = 0f
                visualOffsetPx = 0f
            }
        } else if (source == NestedScrollSource.SideEffect &&
            activeFlingGeneration != 0L &&
            !flingInterruptedByUserInput
        ) {
            if (abs(leftoverY) > OVERDRAG_SLOP_PX &&
                abs(consumedByScroll.y) < abs(deltaForScroll.y) - OVERDRAG_SLOP_PX &&
                sign(leftoverY) == sign(deltaForScroll.y)
            ) {
                flingEdgeHitDirection = if (leftoverY > 0f) 1 else -1
            }
        }

        return Offset(
            x = consumedByScroll.x,
            y = consumedByOverscrollY + consumedByScroll.y + absorbedOverdragY,
        )
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        if (maxOverscrollPx <= 0f) {
            performFling(velocity)
            return
        }

        val activeRawPull = rawPullPx
        if (activeRawPull != 0f) {
            val flickBackIntoList = velocity.y != 0f && sign(velocity.y) != sign(activeRawPull)
            if (flickBackIntoList) {
                invalidateReboundJob()
                rawPullPx = 0f
                visualOffsetPx = 0f
                performFling(velocity)
                return
            }

            // Settle released pull smoothly without injecting a runaway velocity spike.
            performFling(Velocity(x = velocity.x, y = 0f))
            rawPullPx = 0f
            reboundToZero(initialVelocityY = 0f)
            return
        }

        if (abs(velocity.y) < MIN_FLING_BOUNCE_VELOCITY_PX_PER_SEC) {
            if (abs(visualOffsetPx) > SETTLE_EPSILON_PX && reboundJob?.isActive != true) {
                invalidateReboundJob()
                visualOffsetPx = 0f
            }
            performFling(velocity)
            return
        }

        val generation = ++flingGeneration
        activeFlingGeneration = generation
        flingEdgeHitDirection = 0
        flingInterruptedByUserInput = false

        var recordedEdgeHitDirection = 0
        var wasInterrupted = false
        val consumed = try {
            performFling(velocity)
        } finally {
            if (activeFlingGeneration == generation) {
                recordedEdgeHitDirection = flingEdgeHitDirection
                wasInterrupted = flingInterruptedByUserInput
                activeFlingGeneration = 0L
                flingEdgeHitDirection = 0
                flingInterruptedByUserInput = false
            }
        }

        if (flingGeneration != generation) {
            return
        }

        val remainingY = velocity.y - consumed.y
        val hasMatchingEdgeHit = !wasInterrupted &&
            recordedEdgeHitDirection != 0 &&
            sign(remainingY) == recordedEdgeHitDirection.toFloat() &&
            abs(remainingY) >= MIN_FLING_BOUNCE_VELOCITY_PX_PER_SEC

        if (hasMatchingEdgeHit) {
            rawPullPx = 0f
            reboundToZero(initialVelocityY = remainingY)
        } else {
            rawPullPx = 0f
            if (reboundJob?.isActive != true || visualOffsetPx != 0f) {
                invalidateReboundJob()
                visualOffsetPx = 0f
            }
        }
    }

    private suspend fun reboundToZero(initialVelocityY: Float) {
        val startOffset = visualOffsetPx
        val myGeneration = ++reboundGeneration
        if (abs(startOffset) <= SETTLE_EPSILON_PX && abs(initialVelocityY) < MIN_FLING_BOUNCE_VELOCITY_PX_PER_SEC) {
            visualOffsetPx = 0f
            return
        }
        if (currentCoroutineContext()[MonotonicFrameClock] == null) {
            visualOffsetPx = 0f
            return
        }
        val clampedVelocity = initialVelocityY.coerceIn(
            -maxReboundVelocityPxPerSec,
            maxReboundVelocityPxPerSec,
        )
        val spec = AppMotion.overscrollReboundSpec(
            disableAnimations = false,
            visibilityThresholdPx = SETTLE_EPSILON_PX,
        )
        coroutineScope {
            val animJob = launch {
                try {
                    val animatable = Animatable(startOffset)
                    animatable.animateTo(
                        targetValue = 0f,
                        animationSpec = spec,
                        initialVelocity = clampedVelocity,
                    ) {
                        if (reboundGeneration == myGeneration) {
                            visualOffsetPx = value.coerceIn(-maxOverscrollPx, maxOverscrollPx)
                        }
                    }
                    if (reboundGeneration == myGeneration) {
                        visualOffsetPx = 0f
                    }
                } finally {
                    if (reboundGeneration == myGeneration && reboundJob === coroutineContext[Job]) {
                        reboundJob = null
                    }
                }
            }
            if (reboundGeneration == myGeneration) {
                reboundJob = animJob
            } else {
                animJob.cancel()
            }
        }
    }

    private companion object {
        const val SETTLE_EPSILON_PX: Float = 0.5f
        const val OVERDRAG_SLOP_PX: Float = 0.5f
        const val MIN_FLING_BOUNCE_VELOCITY_PX_PER_SEC: Float = 150f
        const val MAX_RAW_PULL_MULTIPLIER: Float = 10f
        const val MAX_REBOUND_VELOCITY_MULTIPLIER: Float = 35f
    }
}

/**
 * [OverscrollFactory] creating vertical-only [SpringOverscrollEffect] instances.
 */
class SpringOverscrollFactory(
    private val maxOverscrollPx: Float,
    private val initialSlope: Float = SpringOverscrollMath.DEFAULT_INITIAL_SLOPE,
    private val reboundDampingRatio: Float = AppMotion.OVERSCROLL_REBOUND_DAMPING_RATIO,
    private val reboundStiffness: Float = AppMotion.OVERSCROLL_REBOUND_STIFFNESS,
) : OverscrollFactory {

    override fun createOverscrollEffect(): OverscrollEffect = SpringOverscrollEffect(
        maxOverscrollPx = maxOverscrollPx,
        initialSlope = initialSlope,
        reboundDampingRatio = reboundDampingRatio,
        reboundStiffness = reboundStiffness,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SpringOverscrollFactory) return false
        return maxOverscrollPx == other.maxOverscrollPx &&
            initialSlope == other.initialSlope &&
            reboundDampingRatio == other.reboundDampingRatio &&
            reboundStiffness == other.reboundStiffness
    }

    override fun hashCode(): Int {
        var result = maxOverscrollPx.hashCode()
        result = 31 * result + initialSlope.hashCode()
        result = 31 * result + reboundDampingRatio.hashCode()
        result = 31 * result + reboundStiffness.hashCode()
        return result
    }
}

/**
 * Remembers the root [OverscrollFactory] gated by [disableAnimations].
 */
@Composable
fun rememberAppOverscrollFactory(disableAnimations: Boolean): OverscrollFactory {
    if (disableAnimations) {
        return NoOpOverscrollFactory
    }
    val maxOverscrollPx = with(LocalDensity.current) { AppMotion.OVERSCROLL_MAX_OFFSET.toPx() }
    return remember(maxOverscrollPx) {
        SpringOverscrollFactory(maxOverscrollPx = maxOverscrollPx)
    }
}
