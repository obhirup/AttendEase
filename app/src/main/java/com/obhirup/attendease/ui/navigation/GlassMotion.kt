package com.obhirup.attendease.ui.navigation

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import com.obhirup.attendease.ui.theme.AppMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Continuous damped drag controller driving the sliding capsule pill, velocity squish/stretch
 * deformation, press enlargement, and responsive 60/120fps horizontal drag scrubbing.
 */
class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    val valueRange: ClosedRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float,
    initialAnimationsEnabled: Boolean,
    val onDragStarted: DampedDragAnimation.(position: Offset) -> Unit,
    val onDragStopped: DampedDragAnimation.(didDrag: Boolean, endPosition: Offset) -> Unit,
    val onDrag: DampedDragAnimation.(size: IntSize, position: Offset, dragAmount: Offset) -> Unit,
    private val uptimeMillisProvider: () -> Long = {
        runCatching { SystemClock.uptimeMillis() }.getOrElse { System.nanoTime() / 1_000_000L }
    },
) {
    var animationsEnabled: Boolean by mutableStateOf(initialAnimationsEnabled)

    private val valueAnimationSpec = spring(1f, 1000f, visibilityThreshold)
    private val velocityAnimationSpec = spring(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = spring(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = spring(0.7f, 250f, 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)
    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()
    private val dragChannel = Channel<Float>(Channel.CONFLATED)
    private var dragConsumerJob: Job? = null
    private var releaseJob: Job? = null

    val value: Float get() = valueAnimation.value
    val progress: Float get() = (value - valueRange.start) / (valueRange.endInclusive - valueRange.start)
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    val modifier: Modifier = Modifier.pointerInput(this) {
        inspectLiquidDragGestures(
            requireDragSlop = true,
            consumeDragEvents = true,
            onDragStart = { down ->
                onDragStarted(down.position)
                press()
            },
            onDragEnd = { didDrag, lastPosition ->
                onDragStopped(didDrag, lastPosition)
                release()
            },
            onDragCancel = { didDrag, lastPosition ->
                onDragStopped(didDrag, lastPosition)
                release()
            },
        ) { change, dragAmount ->
            onDrag(size, change.position, dragAmount)
        }
    }

    private fun ensureDragConsumerRunning() {
        if (dragConsumerJob?.isActive == true) return
        dragConsumerJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            for (target in dragChannel) {
                valueAnimation.snapTo(target)
                if (animationsEnabled) {
                    updateVelocity()
                } else {
                    velocityAnimation.snapTo(0f)
                }
            }
        }
    }

    fun press() {
        if (!animationsEnabled || animationScope.coroutineContext[MonotonicFrameClock] == null) return
        velocityTracker.resetTracking()
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
        }
    }

    fun release() {
        animationScope.launch {
            if (!animationsEnabled || coroutineContext[MonotonicFrameClock] == null) {
                pressProgressAnimation.snapTo(0f)
                scaleXAnimation.snapTo(initialScale)
                scaleYAnimation.snapTo(initialScale)
                velocityAnimation.snapTo(0f)
                return@launch
            }
            androidx.compose.runtime.withFrameNanos { }
            if (value != targetValue) {
                val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                withTimeoutOrNull(250L) {
                    snapshotFlow { valueAnimation.value }
                        .filter { abs(it - valueAnimation.targetValue) < threshold }
                        .first()
                }
            }
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
        }
    }

    /**
     * Updates the capsule position continuously without cancelling/starving mid-drag coroutines
     * at 60–120Hz pointer input rates.
     */
    fun updateValue(value: Float) {
        val target = value.coerceIn(valueRange)
        releaseJob?.cancel()
        releaseJob = null
        ensureDragConsumerRunning()
        dragChannel.trySend(target)
    }

    fun animateToValue(value: Float) {
        val target = value.coerceIn(valueRange)
        dragConsumerJob?.cancel()
        dragConsumerJob = null
        releaseJob?.cancel()
        releaseJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (!animationsEnabled || coroutineContext[MonotonicFrameClock] == null) {
                mutatorMutex.mutate {
                    valueAnimation.snapTo(target)
                    velocityAnimation.snapTo(0f)
                    pressProgressAnimation.snapTo(0f)
                    scaleXAnimation.snapTo(initialScale)
                    scaleYAnimation.snapTo(initialScale)
                }
                return@launch
            }
            mutatorMutex.mutate {
                press()
                launch { valueAnimation.animateTo(target, valueAnimationSpec) }
                if (velocity != 0f) {
                    launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
                }
                release()
            }
        }
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(
            uptimeMillisProvider(),
            Offset(value, 0f),
        )
        val targetVelocity =
            velocityTracker.calculateVelocity().x / (valueRange.endInclusive - valueRange.start)
        if (animationScope.coroutineContext[MonotonicFrameClock] == null) return
        animationScope.launch { velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec) }
    }
}

/**
 * Radial AGSL specular highlight tracked beneath finger touches
 * on the floating glass bar (disabled when animations or translucency are off and pre-API 33).
 */
class InteractiveHighlight(
    val animationScope: CoroutineScope,
    enableEffects: Boolean,
    enableAnimations: Boolean,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
) {
    var enableEffects: Boolean by mutableStateOf(enableEffects)
    var enableAnimations: Boolean by mutableStateOf(enableAnimations)

    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero
    private var liveTouchPosition by mutableStateOf(Offset.Zero)
    private var isTrackingLiveTouch by mutableStateOf(false)

    val pressProgress: Float get() = pressProgressAnimation.value
    val offset: Offset
        get() = (if (isTrackingLiveTouch) liveTouchPosition else positionAnimation.value) - startPosition

    private val shader =
        if (isRuntimeShaderSupported()) {
            RuntimeShader(
                """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""
            )
        } else {
            null
        }

    val modifier: Modifier = Modifier.drawWithContent {
        val progress = if (this@InteractiveHighlight.enableEffects && this@InteractiveHighlight.enableAnimations) {
            pressProgressAnimation.value
        } else {
            0f
        }
        if (progress > 0f) {
            if (shader != null) {
                drawRect(Color.White.copy(0.08f * progress), blendMode = BlendMode.Plus)
                shader.apply {
                    val activePos = if (isTrackingLiveTouch) liveTouchPosition else positionAnimation.value
                    val p = position(size, activePos)
                    setFloatUniform("size", size.width, size.height)
                    setColorUniform("color", Color.White.copy(0.15f * progress))
                    setFloatUniform("radius", size.minDimension * 1.5f)
                    setFloatUniform("position", p.x.fastCoerceIn(0f, size.width), p.y.fastCoerceIn(0f, size.height))
                }
                drawRect(ShaderBrush(shader.asComposeShader()), blendMode = BlendMode.Plus)
            } else {
                drawRect(Color.White.copy(0.16f * progress), blendMode = BlendMode.Plus)
            }
        }
        drawContent()
    }

    val gestureModifier: Modifier = Modifier.pointerInput(this) {
        inspectLiquidDragGestures(
            requireDragSlop = false,
            consumeDragEvents = false,
            onDragStart = { down ->
                if (!this@InteractiveHighlight.enableEffects || !this@InteractiveHighlight.enableAnimations) return@inspectLiquidDragGestures
                startPosition = down.position
                liveTouchPosition = down.position
                isTrackingLiveTouch = true
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                    launch { positionAnimation.snapTo(startPosition) }
                }
            },
            onDragEnd = { _, lastPosition ->
                isTrackingLiveTouch = false
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    positionAnimation.snapTo(lastPosition)
                    positionAnimation.animateTo(startPosition, positionAnimationSpec)
                }
            },
            onDragCancel = { _, lastPosition ->
                isTrackingLiveTouch = false
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    positionAnimation.snapTo(lastPosition)
                    positionAnimation.animateTo(startPosition, positionAnimationSpec)
                }
            },
        ) { change, _ ->
            if (!this@InteractiveHighlight.enableEffects || !this@InteractiveHighlight.enableAnimations) return@inspectLiquidDragGestures
            liveTouchPosition = change.position
        }
    }
}

/**
 * Single-source-of-truth lens gesture and physics controller binding [GlassFloatingNavBar] 1:1
 * to the primary [PagerState].
 *
 * - Supports quick slot taps, remote touch-and-hold (~100ms) catch-up glide, and absolute-X
 *   pointer scrubbing locked 1:1 to `resolveAbsolutePointerPageFraction` inside a single
 *   `pagerState.scroll(MutatePriority.UserInput)` session.
 * - Interrupting an active spring settle resumes seamlessly from the exact current fractional
 *   page (`currentPage + currentPageOffsetFraction`).
 * - Settles on release and slot tap via `pagerState.animateScrollToPage` using
 *   [AppMotion.spatialSpec], or instant `scrollToPage` when animations are disabled.
 */
@Stable
class LiquidLensController(
    private val pagerState: PagerState,
    private val tabCount: Int,
    private val animationScope: CoroutineScope,
    initialAnimationsEnabled: Boolean,
    initialIsLtr: Boolean,
    initialBarWidthPx: Float,
    initialTabWidthPx: Float,
    initialHorizontalPaddingPx: Float,
    private val onTabCommitted: (Int) -> Unit,
    private val onSlotCrossedHaptic: () -> Unit,
    private val onDragEndedHaptic: () -> Unit,
) {
    var animationsEnabled: Boolean = initialAnimationsEnabled
    var isLtr: Boolean = initialIsLtr
    var barWidthPx: Float = initialBarWidthPx
    var tabWidthPx: Float = initialTabWidthPx
    var horizontalPaddingPx: Float = initialHorizontalPaddingPx

    var isHoldOrDragActive: Boolean = false
        private set

    private val pressedScale = 78f / 56f
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = spring(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = spring(0.7f, 250f, 0.001f)
    private val panelReboundSpec = spring(1f, 300f, 0.5f)
    private val velocityDampSpec = spring(0.5f, 300f, 0.05f)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(1f, 0.001f)
    private val scaleYAnimation = Animatable(1f, 0.001f)
    private val panelOffsetAnimation = Animatable(0f, 0.5f)
    private val velocityAnimation = Animatable(0f, 0.05f)

    private var livePanelDragPx by mutableFloatStateOf(0f)
    private var liveSquishVelocity by mutableFloatStateOf(0f)
    private var isDraggingVisual by mutableStateOf(false)

    private var dragJob: Job? = null
    private var settleJob: Job? = null
    private var releaseJob: Job? = null
    private var panelReleaseJob: Job? = null
    private var tapClaimedInGesture: Boolean = false
    private var didMovePastSlop: Boolean = false
    private var engagedViaHold: Boolean = false
    private var engagedStartX: Float = 0f
    private var latestPointerX: Float = 0f
    private var dragSessionActive: Boolean = false

    val pressProgress: Float
        get() = if (animationsEnabled) pressProgressAnimation.value else 0f

    val scaleX: Float
        get() = if (animationsEnabled) scaleXAnimation.value else 1f

    val scaleY: Float
        get() = if (animationsEnabled) scaleYAnimation.value else 1f

    val velocity: Float
        get() = if (!animationsEnabled) {
            0f
        } else if (isDraggingVisual) {
            liveSquishVelocity
        } else {
            velocityAnimation.value
        }

    fun panelOffsetPx(maxOffsetPx: Float): Float {
        if (!animationsEnabled) return 0f
        val rawOffset = if (isDraggingVisual) livePanelDragPx else panelOffsetAnimation.value
        val safeWidth = barWidthPx.coerceAtLeast(1f)
        val fraction = (rawOffset / safeWidth).fastCoerceIn(-1f, 1f)
        return maxOffsetPx * fraction.sign * EaseOut.transform(abs(fraction))
    }

    private fun isAwayFromCurrentLens(pointerX: Float): Boolean {
        val currentFraction = resolveClampedPagerFraction(
            currentPage = pagerState.currentPage,
            currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
            tabCount = tabCount,
        )
        val pointerSlot = resolveTabIndexForDrag(
            pointerX = pointerX,
            barWidthPx = barWidthPx,
            horizontalPaddingPx = horizontalPaddingPx,
            tabCount = tabCount,
            isLtr = isLtr,
        )
        val pointerFraction = resolveAbsolutePointerPageFraction(
            pointerX = pointerX,
            tabWidthPx = tabWidthPx,
            tabsCount = tabCount,
            isRtl = !isLtr,
            horizontalPaddingPx = horizontalPaddingPx,
        )
        return pointerSlot != currentFraction.roundToInt() || abs(pointerFraction - currentFraction) > 0.50f
    }

    val modifier: Modifier = Modifier.pointerInput(this) {
        val velocityTracker = VelocityTracker()
        val rawSlop = viewConfiguration.touchSlop
        val dragEngageSlop = if (rawSlop > 0f) rawSlop * 0.65f else 1f
        inspectLiquidDragGestures(
            requireDragSlop = true,
            consumeDragEvents = true,
            holdTimeoutMillis = 100L,
            shouldStartHold = { down -> isAwayFromCurrentLens(down.position.x) },
            onDragStart = { down ->
                tapClaimedInGesture = false
                didMovePastSlop = false
                engagedViaHold = false
                isHoldOrDragActive = false
                engagedStartX = down.position.x
                latestPointerX = down.position.x
                velocityTracker.resetTracking()
                velocityTracker.addPosition(down.uptimeMillis, down.position)
                press()
            },
            onPointerEngaged = { position, fromHold ->
                isHoldOrDragActive = true
                engagedViaHold = fromHold
                engagedStartX = position.x
                latestPointerX = position.x
                if (fromHold) {
                    didMovePastSlop = false
                } else {
                    didMovePastSlop = true
                }
                onSlotCrossedHaptic()
                beginDragSession(initialPointerX = position.x)
            },
            onDragEnd = { didDrag, lastPosition ->
                val velocityX = velocityTracker.calculateVelocity().x
                endDragSession(
                    didDrag = didDrag || didMovePastSlop,
                    engagedHold = engagedViaHold,
                    endPositionX = lastPosition.x,
                    velocityPxPerSec = velocityX,
                )
            },
            onDragCancel = { didDrag, lastPosition ->
                endDragSession(
                    didDrag = didDrag || didMovePastSlop,
                    engagedHold = engagedViaHold,
                    endPositionX = lastPosition.x,
                    velocityPxPerSec = 0f,
                )
            },
        ) { change, dragAmount ->
            if (!didMovePastSlop && abs(change.position.x - engagedStartX) > dragEngageSlop) {
                didMovePastSlop = true
            }
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            val instantVelocityX = velocityTracker.calculateVelocity().x
            dispatchPointerUpdate(
                pointerX = change.position.x,
                deltaPx = dragAmount.x,
                instantVelocityPxPerSec = instantVelocityX,
            )
        }
    }

    fun onSlotTapped(targetIndex: Int) {
        tapClaimedInGesture = true
        val clamped = targetIndex.coerceIn(0, (tabCount - 1).coerceAtLeast(0))
        onTabCommitted(clamped)
        settleToPage(clamped)
    }

    private fun press() {
        if (!animationsEnabled || animationScope.coroutineContext[MonotonicFrameClock] == null) return
        releaseJob?.cancel()
        releaseJob = null
        panelReleaseJob?.cancel()
        panelReleaseJob = null
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
        }
    }

    private fun release() {
        val endPanel = livePanelDragPx
        val endVelocity = liveSquishVelocity
        isDraggingVisual = false
        livePanelDragPx = 0f
        liveSquishVelocity = 0f

        releaseJob?.cancel()
        releaseJob = animationScope.launch {
            if (!animationsEnabled || coroutineContext[MonotonicFrameClock] == null) {
                pressProgressAnimation.snapTo(0f)
                scaleXAnimation.snapTo(1f)
                scaleYAnimation.snapTo(1f)
                return@launch
            }
            if (pagerState.isScrollInProgress) {
                withTimeoutOrNull(220L) {
                    snapshotFlow { pagerState.isScrollInProgress }
                        .filter { !it }
                        .first()
                }
            }
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(1f, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(1f, scaleYAnimationSpec) }
        }

        panelReleaseJob?.cancel()
        if (endPanel != 0f || endVelocity != 0f) {
            panelReleaseJob = animationScope.launch {
                if (!animationsEnabled || coroutineContext[MonotonicFrameClock] == null) {
                    panelOffsetAnimation.snapTo(0f)
                    velocityAnimation.snapTo(0f)
                    return@launch
                }
                launch {
                    panelOffsetAnimation.snapTo(endPanel)
                    panelOffsetAnimation.animateTo(0f, panelReboundSpec)
                }
                launch {
                    velocityAnimation.snapTo(endVelocity)
                    velocityAnimation.animateTo(0f, velocityDampSpec)
                }
            }
        } else {
            panelReleaseJob = null
        }
    }

    private fun beginDragSession(initialPointerX: Float) {
        settleJob?.cancel()
        settleJob = null

        val prevDrag = dragJob
        dragJob = null
        dragSessionActive = true
        latestPointerX = initialPointerX

        isDraggingVisual = true
        livePanelDragPx = if (animationsEnabled) panelOffsetAnimation.value else 0f
        liveSquishVelocity = 0f

        dragJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            prevDrag?.cancelAndJoin()
            var lastPage = pagerState.currentPage
            var caughtUp = false
            var lastFrameNanos = 0L
            try {
                pagerState.scroll(MutatePriority.UserInput) {
                    while (isActive && dragSessionActive) {
                        if (coroutineContext[MonotonicFrameClock] != null) {
                            withFrameNanos { frameNanos ->
                                if (!dragSessionActive) return@withFrameNanos
                                val dt = if (lastFrameNanos == 0L) {
                                    1f / 120f
                                } else {
                                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.050f)
                                }
                                lastFrameNanos = frameNanos

                                val rawTarget = resolveAbsolutePointerPageFraction(
                                    pointerX = latestPointerX,
                                    tabWidthPx = tabWidthPx,
                                    tabsCount = tabCount,
                                    isRtl = !isLtr,
                                    horizontalPaddingPx = horizontalPaddingPx,
                                )
                                val currentPagerFraction = resolveClampedPagerFraction(
                                    currentPage = pagerState.currentPage,
                                    currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                                    tabCount = tabCount,
                                )
                                val nextFraction = if (caughtUp || !animationsEnabled) {
                                    caughtUp = true
                                    if (animationsEnabled) rawTarget else rawTarget.roundToInt().toFloat()
                                } else {
                                    val stepped = stepCatchUpPageFraction(
                                        currentFraction = currentPagerFraction,
                                        targetFraction = rawTarget,
                                        deltaTimeSeconds = dt,
                                        instant = false,
                                    )
                                    if (abs(rawTarget - stepped) <= 0.003f) {
                                        caughtUp = true
                                    }
                                    stepped
                                }
                                val pageStepPx =
                                    (pagerState.layoutInfo.pageSize + pagerState.layoutInfo.pageSpacing).toFloat()
                                if (pageStepPx > 0f) {
                                    val deltaPx = (nextFraction - currentPagerFraction) * pageStepPx
                                    if (abs(deltaPx) > 0.001f) {
                                        scrollBy(deltaPx)
                                    }
                                }
                                if (animationsEnabled && !didMovePastSlop) {
                                    liveSquishVelocity =
                                        ((nextFraction - currentPagerFraction) / dt).coerceIn(-6f, 6f)
                                }
                                val newPage = pagerState.currentPage
                                if (newPage != lastPage) {
                                    lastPage = newPage
                                    onSlotCrossedHaptic()
                                }
                            }
                        } else {
                            val rawTarget = resolveAbsolutePointerPageFraction(
                                pointerX = latestPointerX,
                                tabWidthPx = tabWidthPx,
                                tabsCount = tabCount,
                                isRtl = !isLtr,
                                horizontalPaddingPx = horizontalPaddingPx,
                            )
                            val currentPagerFraction = resolveClampedPagerFraction(
                                currentPage = pagerState.currentPage,
                                currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                                tabCount = tabCount,
                            )
                            val target = if (animationsEnabled) rawTarget else rawTarget.roundToInt().toFloat()
                            val pageStepPx =
                                (pagerState.layoutInfo.pageSize + pagerState.layoutInfo.pageSpacing).toFloat()
                            if (pageStepPx > 0f) {
                                scrollBy((target - currentPagerFraction) * pageStepPx)
                            }
                            break
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Interrupted cleanly by settle or a subsequent gesture.
            }
        }
    }

    private fun dispatchPointerUpdate(
        pointerX: Float,
        deltaPx: Float,
        instantVelocityPxPerSec: Float,
    ) {
        latestPointerX = pointerX
        if (animationsEnabled) {
            val safeBarWidth = barWidthPx.coerceAtLeast(1f)
            livePanelDragPx = (livePanelDragPx + deltaPx).coerceIn(-safeBarWidth, safeBarWidth)
            if (didMovePastSlop) {
                val safeSlotWidth = tabWidthPx.coerceAtLeast(1f)
                val orientedVelocity = if (isLtr) instantVelocityPxPerSec else -instantVelocityPxPerSec
                liveSquishVelocity = (orientedVelocity / safeSlotWidth).coerceIn(-6f, 6f)
            }
        }
    }

    private fun endDragSession(
        didDrag: Boolean,
        engagedHold: Boolean,
        endPositionX: Float,
        velocityPxPerSec: Float,
    ) {
        dragSessionActive = false
        isHoldOrDragActive = false

        if (didDrag) {
            val currentFraction = resolveClampedPagerFraction(
                currentPage = pagerState.currentPage,
                currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                tabCount = tabCount,
            )
            val targetPage = resolveTargetPageForRelease(
                currentPageFraction = currentFraction,
                velocityPxPerSec = velocityPxPerSec,
                slotWidthPx = tabWidthPx,
                tabCount = tabCount,
                isLtr = isLtr,
            )
            onDragEndedHaptic()
            onTabCommitted(targetPage)
            settleToPage(targetPage)
        } else if (engagedHold) {
            val heldPage = resolveAbsolutePointerPageFraction(
                pointerX = endPositionX,
                tabWidthPx = tabWidthPx,
                tabsCount = tabCount,
                isRtl = !isLtr,
                horizontalPaddingPx = horizontalPaddingPx,
            ).roundToInt().coerceIn(0, (tabCount - 1).coerceAtLeast(0))
            onDragEndedHaptic()
            onTabCommitted(heldPage)
            settleToPage(heldPage)
        } else if (!tapClaimedInGesture) {
            val currentFraction = resolveClampedPagerFraction(
                currentPage = pagerState.currentPage,
                currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                tabCount = tabCount,
            )
            val nearestPage = currentFraction.roundToInt().coerceIn(0, (tabCount - 1).coerceAtLeast(0))
            onTabCommitted(nearestPage)
            settleToPage(nearestPage)
        }

        release()
    }

    private fun settleToPage(targetPage: Int) {
        val clamped = targetPage.coerceIn(0, (tabCount - 1).coerceAtLeast(0))
        dragSessionActive = false
        val prevDrag = dragJob
        dragJob = null

        settleJob?.cancel()
        settleJob = animationScope.launch {
            prevDrag?.cancelAndJoin()
            if (animationsEnabled && coroutineContext[MonotonicFrameClock] != null) {
                pagerState.animateScrollToPage(
                    page = clamped,
                    animationSpec = AppMotion.spatialSpec(disableAnimations = false),
                )
            } else {
                pagerState.scrollToPage(page = clamped)
            }
        }
    }
}

private fun currentGestureUptimeMillis(): Long =
    runCatching { SystemClock.uptimeMillis() }.getOrElse { System.nanoTime() / 1_000_000L }

/**
 * Tracks a pointer through its full lifetime across bounds and child clickables, supporting
 * optional touch-and-hold catch-up initiation ([holdTimeoutMillis]) and immediate horizontal
 * engagement past touch slop while delivering reliable [onDragEnd] / [onDragCancel].
 */
suspend fun PointerInputScope.inspectLiquidDragGestures(
    requireDragSlop: Boolean = false,
    consumeDragEvents: Boolean = false,
    holdTimeoutMillis: Long = 0L,
    shouldStartHold: (down: PointerInputChange) -> Boolean = { false },
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onPointerEngaged: (position: Offset, viaHold: Boolean) -> Unit = { _, _ -> },
    onDragEnd: (didDrag: Boolean, lastPosition: Offset) -> Unit = { _, _ -> },
    onDragCancel: (didDrag: Boolean, lastPosition: Offset) -> Unit = { _, _ -> },
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onDragStart(down)
        val startX = down.position.x
        var lastPosition = down.position
        var startedTracking = !requireDragSlop
        var movedPastSlop = !requireDragSlop
        val rawSlop = viewConfiguration.touchSlop
        val effectiveSlop = if (rawSlop > 0f) rawSlop * 0.65f else 1f
        val trackHold = requireDragSlop && holdTimeoutMillis > 0L && shouldStartHold(down)
        val holdDeadlineMs = if (trackHold) currentGestureUptimeMillis() + holdTimeoutMillis else 0L
        if (!requireDragSlop) {
            onDrag(down, Offset.Zero)
        }
        var activePointer = down.id
        var completedCleanly = false
        while (true) {
            val event = if (!startedTracking && trackHold) {
                val remainingMs = (holdDeadlineMs - currentGestureUptimeMillis()).coerceAtLeast(1L)
                val timedOut = withTimeoutOrNull(remainingMs) {
                    awaitPointerEvent(PointerEventPass.Main)
                }
                if (timedOut == null) {
                    startedTracking = true
                    onPointerEngaged(lastPosition, true)
                    continue
                }
                timedOut
            } else {
                awaitPointerEvent(PointerEventPass.Main)
            }
            val change = event.changes.fastFirstOrNull { it.id == activePointer }
                ?: event.changes.firstOrNull { it.pressed }?.also { activePointer = it.id }
            if (change == null) {
                break
            }
            if (change.changedToUpIgnoreConsumed()) {
                lastPosition = change.position
                if (!startedTracking && abs(lastPosition.x - startX) > effectiveSlop) {
                    startedTracking = true
                    movedPastSlop = true
                    onPointerEngaged(lastPosition, false)
                    onDrag(change, change.positionChange())
                }
                if (startedTracking && consumeDragEvents) {
                    change.consume()
                }
                completedCleanly = true
                break
            }
            if (!change.pressed) {
                break
            }
            lastPosition = change.position
            if (!startedTracking && abs(lastPosition.x - startX) > effectiveSlop) {
                startedTracking = true
                movedPastSlop = true
                if (consumeDragEvents) {
                    change.consume()
                }
                onPointerEngaged(lastPosition, false)
                onDrag(change, change.positionChange())
            } else if (startedTracking) {
                val delta = change.positionChange()
                if (!movedPastSlop && abs(lastPosition.x - startX) > effectiveSlop) {
                    movedPastSlop = true
                }
                if (consumeDragEvents) {
                    change.consume()
                }
                onDrag(change, delta)
            }
        }
        if (completedCleanly) {
            onDragEnd(movedPastSlop, lastPosition)
        } else {
            onDragCancel(movedPastSlop, lastPosition)
        }
    }
}
