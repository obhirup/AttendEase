package com.obhirup.attendease.ui.navigation

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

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
    val pressProgress: Float get() = pressProgressAnimation.value
    val offset: Offset get() = positionAnimation.value - startPosition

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
                    val p = position(size, positionAnimation.value)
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
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                    launch { positionAnimation.snapTo(startPosition) }
                }
            },
            onDragEnd = { _, _ ->
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                }
            },
            onDragCancel = { _, _ ->
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                }
            },
        ) { change, _ ->
            if (!this@InteractiveHighlight.enableEffects || !this@InteractiveHighlight.enableAnimations) return@inspectLiquidDragGestures
            animationScope.launch { positionAnimation.snapTo(change.position) }
        }
    }
}

/**
 * Tracks a pointer through its full lifetime across bounds and child clickables, engaging
 * horizontal dragging immediately past touch slop and delivering reliable [onDragEnd] or
 * [onDragCancel] with the latest known pointer coordinates.
 */
suspend fun PointerInputScope.inspectLiquidDragGestures(
    requireDragSlop: Boolean = false,
    consumeDragEvents: Boolean = false,
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onDragEnd: (didDrag: Boolean, lastPosition: Offset) -> Unit = { _, _ -> },
    onDragCancel: (didDrag: Boolean, lastPosition: Offset) -> Unit = { _, _ -> },
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onDragStart(down)
        val startX = down.position.x
        var lastPosition = down.position
        var startedDrag = !requireDragSlop
        val rawSlop = viewConfiguration.touchSlop
        val effectiveSlop = if (rawSlop > 0f) rawSlop * 0.65f else 1f
        if (!requireDragSlop) {
            onDrag(down, Offset.Zero)
        }
        var activePointer = down.id
        var completedCleanly = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.fastFirstOrNull { it.id == activePointer }
                ?: event.changes.firstOrNull { it.pressed }?.also { activePointer = it.id }
            if (change == null) {
                break
            }
            if (change.changedToUpIgnoreConsumed()) {
                lastPosition = change.position
                if (!startedDrag && abs(lastPosition.x - startX) > effectiveSlop) {
                    startedDrag = true
                    onDrag(change, change.positionChange())
                }
                if (startedDrag && consumeDragEvents) {
                    change.consume()
                }
                completedCleanly = true
                break
            }
            if (!change.pressed) {
                break
            }
            lastPosition = change.position
            if (!startedDrag && abs(lastPosition.x - startX) > effectiveSlop) {
                startedDrag = true
                if (consumeDragEvents) {
                    change.consume()
                }
                onDrag(change, change.positionChange())
            } else if (startedDrag) {
                val delta = change.positionChange()
                if (consumeDragEvents) {
                    change.consume()
                }
                onDrag(change, delta)
            }
        }
        if (completedCleanly) {
            onDragEnd(startedDrag, lastPosition)
        } else {
            onDragCancel(startedDrag, lastPosition)
        }
    }
}
