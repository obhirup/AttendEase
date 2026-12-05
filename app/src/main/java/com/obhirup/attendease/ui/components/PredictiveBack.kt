package com.obhirup.attendease.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import com.obhirup.attendease.ui.theme.AppMotion
import com.obhirup.attendease.ui.theme.LocalAppPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Pure predictive-back & Capy Reader Shared Axis X motion math mapping normalized progress
 * (`0f..1f`) into render-phase transforms, bypassing strictly to identity when
 * [disableAnimations] is `true`.
 */
object PredictiveBackMath {

    /**
     * Clamps predictive back gesture progress cleanly into `[0f, 1f]`.
     */
    fun clampProgress(progress: Float): Float =
        if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f

    /**
     * Port of `jocmp/capyreader` `MaterialSharedAxisX` horizontal slide fraction
     * (`FastOutSlowInEasing` over `300ms`), locked at `0f` when [disableAnimations] is `true`.
     */
    fun resolveSharedAxisSlideFraction(
        progress: Float,
        disableAnimations: Boolean,
    ): Float {
        if (disableAnimations) return 0f
        return FastOutSlowInEasing.transform(clampProgress(progress))
    }

    /**
     * Port of `jocmp/capyreader` `materialSharedAxisXOut` horizontal translation for the outgoing
     * screen (`0 -> -(width * 0.10f)` when [forward], `0 -> +(width * 0.10f)` on back/pop).
     *
     * Note: [swipeEdge] is accepted so callers pass the system event edge uniformly; Shared Axis X
     * back always travels along the hierarchy axis (`0 -> +10%`) to stay continuous with tap-back
     * (`popTransitionSpec`).
     */
    fun resolveSharedAxisOutgoingTranslationX(
        progress: Float,
        widthPx: Float,
        forward: Boolean,
        disableAnimations: Boolean,
        offsetFactor: Float = AppMotion.SHARED_AXIS_OFFSET_FACTOR,
        @Suppress("UNUSED_PARAMETER") swipeEdge: Int = BackEventCompat.EDGE_NONE,
    ): Float {
        if (disableAnimations || !widthPx.isFinite() || widthPx <= 0f) return 0f
        val distance = widthPx * offsetFactor * resolveSharedAxisSlideFraction(progress, disableAnimations = false)
        return if (forward) -distance else distance
    }

    /**
     * Continuous Shared Axis X fade-out for the top outgoing overlay (`1f -> 0f` smoothly across
     * `0f..1f` with [FastOutSlowInEasing] and no premature zero-out dead zone). Composited with
     * [CompositingStrategy.Offscreen] over the opaque `alpha = 1f` parent layer to avoid gradient
     * brightness flashes.
     */
    fun resolveSharedAxisOutgoingAlpha(
        progress: Float,
        disableAnimations: Boolean,
    ): Float {
        if (disableAnimations) return 1f
        val eased = FastOutSlowInEasing.transform(clampProgress(progress))
        return (1f - eased).coerceIn(0f, 1f)
    }

    /**
     * Port of `jocmp/capyreader` `materialSharedAxisXIn` horizontal translation for the incoming
     * screen (`+(width * 0.10f) -> 0` when [forward], `-(width * 0.10f) -> 0` on back/pop).
     */
    fun resolveSharedAxisIncomingTranslationX(
        progress: Float,
        widthPx: Float,
        forward: Boolean,
        disableAnimations: Boolean,
        offsetFactor: Float = AppMotion.SHARED_AXIS_OFFSET_FACTOR,
    ): Float {
        if (disableAnimations || !widthPx.isFinite() || widthPx <= 0f) return 0f
        val remaining = widthPx * offsetFactor * (1f - resolveSharedAxisSlideFraction(progress, disableAnimations = false))
        return if (forward) remaining else -remaining
    }

    /**
     * Continuous Shared Axis X fade-in for the incoming top overlay during forward open (`0f -> 1f`
     * continuously across `0f..1f` via [FastOutSlowInEasing] with zero delay gap).
     */
    fun resolveSharedAxisIncomingAlpha(
        progress: Float,
        disableAnimations: Boolean,
    ): Float {
        if (disableAnimations) return 1f
        return FastOutSlowInEasing.transform(clampProgress(progress)).coerceIn(0f, 1f)
    }

    /**
     * Underlying parent layer alpha during Shared Axis X transitions (`FORWARD_TO_CHILD` and
     * `BACK_TO_PARENT`): always strictly `1f` so the base layer never dips below full opacity or
     * flashes raw background behind the transitioning gradient.
     */
    @Suppress("UNUSED_PARAMETER")
    fun resolveSharedAxisParentAlpha(
        progress: Float = 0f,
        disableAnimations: Boolean = false,
    ): Float = 1f

    /**
     * Remaining Capy Reader `300ms` duration when committing a predictive back gesture continuously
     * from [releaseProgress] to `1f`.
     */
    fun resolveRemainingDurationMillis(
        releaseProgress: Float,
        totalDurationMillis: Int = AppMotion.SHARED_AXIS_X_DURATION_MS,
        disableAnimations: Boolean,
    ): Int {
        if (disableAnimations || totalDurationMillis <= 0) return 0
        return ((1f - clampProgress(releaseProgress)) * totalDurationMillis).roundToInt().coerceAtLeast(0)
    }

    /**
     * Smooth recovery duration when cancelling a predictive back gesture back from
     * [releaseProgress] to `0f`.
     */
    fun resolveCancelDurationMillis(
        releaseProgress: Float,
        totalDurationMillis: Int = AppMotion.SHARED_AXIS_X_DURATION_MS,
        disableAnimations: Boolean,
    ): Int {
        if (disableAnimations || totalDurationMillis <= 0) return 0
        val p = clampProgress(releaseProgress)
        if (p <= 0.001f) return 0
        return (p * totalDurationMillis).roundToInt().coerceIn(120, totalDurationMillis)
    }

    /**
     * Smooth M3 compact scale curve (`1f -> minScale`) used for dialog and selection-bar scrubs,
     * locked at `1f` when [disableAnimations] is `true`.
     */
    fun resolveScale(
        progress: Float,
        disableAnimations: Boolean,
        minScale: Float = AppMotion.PREDICTIVE_BACK_COMPACT_MIN_SCALE,
    ): Float {
        if (disableAnimations) return 1f
        val p = clampProgress(progress)
        val decelerated = 1f - (1f - p) * (1f - p)
        return lerp(1f, minScale, decelerated)
    }

    /**
     * Edge-aware horizontal shift away from the active [swipeEdge] for compact dialog scrubs.
     */
    fun resolveTranslationX(
        progress: Float,
        swipeEdge: Int,
        maxShiftPx: Float,
        disableAnimations: Boolean,
    ): Float {
        if (disableAnimations || !maxShiftPx.isFinite() || maxShiftPx <= 0f) return 0f
        val p = clampProgress(progress)
        val decelerated = 1f - (1f - p) * (1f - p)
        val direction = when (swipeEdge) {
            BackEventCompat.EDGE_LEFT -> 1f
            BackEventCompat.EDGE_RIGHT -> -1f
            else -> 0f
        }
        return direction * maxShiftPx * decelerated
    }

    /**
     * Subtle alpha attenuation (`1f -> minAlpha`) for selection bars/dialogs during predictive back
     * scrub, locked at `1f` when [disableAnimations] is `true`.
     */
    fun resolveAlpha(
        progress: Float,
        disableAnimations: Boolean,
        minAlpha: Float = AppMotion.PREDICTIVE_BACK_SELECTION_MIN_ALPHA,
    ): Float {
        if (disableAnimations) return 1f
        return lerp(1f, minAlpha, clampProgress(progress))
    }
}

/**
 * Phases of a two-layer Capy Reader Shared Axis X transition channel between a parent layer and an
 * overlay child layer.
 */
enum class SharedAxisChannelPhase {
    IDLE_PARENT,
    FORWARD_TO_CHILD,
    IDLE_CHILD,
    BACK_TO_PARENT,
}

/**
 * Coordinates 1:1 predictive-back scrubbing, continuous release-commit completion, smooth cancel
 * recovery, forward open, and tap-back transitions across both outgoing and underlying Shared Axis X
 * layers with zero per-frame recomposition.
 */
@Stable
class SharedAxisTransitionChannel(
    private val scope: CoroutineScope,
) {
    private val progressAnimatable = Animatable(0f)
    private var activeJob: Job? = null
    private var generation: Long = 0L

    var phase: SharedAxisChannelPhase by mutableStateOf(SharedAxisChannelPhase.IDLE_PARENT)
        private set

    var activeChildKey: Any? by mutableStateOf(null)
        private set

    var parentKey: Any? by mutableStateOf(null)
        private set

    var commitInFlightKey: Any? by mutableStateOf(null)
        private set

    var swipeEdge: Int by mutableIntStateOf(BackEventCompat.EDGE_NONE)
        private set

    val progress: Float
        get() = progressAnimatable.value

    suspend fun resetToParent() {
        generation++
        activeJob?.cancel()
        activeJob = null
        phase = SharedAxisChannelPhase.IDLE_PARENT
        activeChildKey = null
        parentKey = null
        commitInFlightKey = null
        swipeEdge = BackEventCompat.EDGE_NONE
        progressAnimatable.snapTo(0f)
    }

    suspend fun onChildShown(
        childKey: Any,
        parentKey: Any?,
        disableAnimations: Boolean,
    ) {
        val opGen = ++generation
        activeJob?.cancel()
        activeJob = null
        commitInFlightKey = null
        swipeEdge = BackEventCompat.EDGE_NONE
        this.activeChildKey = childKey
        this.parentKey = parentKey

        if (disableAnimations) {
            phase = SharedAxisChannelPhase.IDLE_CHILD
            progressAnimatable.snapTo(1f)
            return
        }

        phase = SharedAxisChannelPhase.FORWARD_TO_CHILD
        progressAnimatable.snapTo(0f)
        activeJob = scope.launch {
            try {
                progressAnimatable.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = AppMotion.SHARED_AXIS_X_DURATION_MS,
                        easing = LinearEasing,
                    ),
                )
                if (generation == opGen) {
                    phase = SharedAxisChannelPhase.IDLE_CHILD
                }
            } catch (_: CancellationException) {
                // Superseded by back navigation or quick close.
            }
        }
    }

    suspend fun onChildHidden(
        childKey: Any,
        disableAnimations: Boolean,
    ) {
        if (commitInFlightKey == childKey) {
            commitInFlightKey = null
            return
        }
        if (activeChildKey != childKey) return

        val opGen = ++generation
        val startProgress = when (phase) {
            SharedAxisChannelPhase.FORWARD_TO_CHILD -> (1f - progressAnimatable.value).coerceIn(0f, 0.99f)
            SharedAxisChannelPhase.BACK_TO_PARENT -> progressAnimatable.value.coerceIn(0f, 0.99f)
            else -> 0f
        }
        activeJob?.cancel()
        activeJob = null

        if (disableAnimations) {
            phase = SharedAxisChannelPhase.IDLE_PARENT
            activeChildKey = null
            parentKey = null
            commitInFlightKey = null
            swipeEdge = BackEventCompat.EDGE_NONE
            progressAnimatable.snapTo(0f)
            return
        }

        phase = SharedAxisChannelPhase.BACK_TO_PARENT
        swipeEdge = BackEventCompat.EDGE_NONE
        progressAnimatable.snapTo(startProgress)
        val remainingMs = PredictiveBackMath.resolveRemainingDurationMillis(
            releaseProgress = startProgress,
            disableAnimations = false,
        )
        activeJob = scope.launch {
            try {
                if (remainingMs > 0) {
                    progressAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = remainingMs,
                            easing = LinearEasing,
                        ),
                    )
                } else {
                    progressAnimatable.snapTo(1f)
                }
                if (generation == opGen) {
                    phase = SharedAxisChannelPhase.IDLE_PARENT
                    activeChildKey = null
                    parentKey = null
                }
            } catch (_: CancellationException) {
                // Superseded by re-open or reset.
            }
        }
    }

    suspend fun collectBackGesture(
        childKey: Any,
        progressFlow: Flow<BackEventCompat>,
        disableAnimations: Boolean,
        onCommit: () -> Unit,
    ) {
        val gestureGen = ++generation
        val initialBackProgress = if (phase == SharedAxisChannelPhase.FORWARD_TO_CHILD) {
            (1f - progressAnimatable.value).coerceIn(0f, 1f)
        } else {
            0f
        }
        activeJob?.cancel()
        activeJob = null
        activeChildKey = childKey
        commitInFlightKey = null
        swipeEdge = BackEventCompat.EDGE_NONE

        if (!disableAnimations) {
            phase = SharedAxisChannelPhase.BACK_TO_PARENT
            progressAnimatable.snapTo(initialBackProgress)
        }

        try {
            progressFlow.collect { backEvent ->
                swipeEdge = backEvent.swipeEdge
                if (!disableAnimations) {
                    phase = SharedAxisChannelPhase.BACK_TO_PARENT
                    progressAnimatable.snapTo(PredictiveBackMath.clampProgress(backEvent.progress))
                }
            }

            if (disableAnimations) {
                generation++
                phase = SharedAxisChannelPhase.IDLE_PARENT
                activeChildKey = null
                parentKey = null
                commitInFlightKey = null
                swipeEdge = BackEventCompat.EDGE_NONE
                progressAnimatable.snapTo(0f)
                onCommit()
                return
            }

            val commitGen = ++generation
            val releaseProgress = PredictiveBackMath.clampProgress(progressAnimatable.value)
            val remainingMs = PredictiveBackMath.resolveRemainingDurationMillis(
                releaseProgress = releaseProgress,
                disableAnimations = false,
            )
            commitInFlightKey = childKey
            phase = SharedAxisChannelPhase.BACK_TO_PARENT
            activeJob = scope.launch {
                try {
                    if (remainingMs > 0) {
                        progressAnimatable.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = remainingMs,
                                easing = LinearEasing,
                            ),
                        )
                    } else {
                        progressAnimatable.snapTo(1f)
                    }
                    if (generation == commitGen) {
                        phase = SharedAxisChannelPhase.IDLE_PARENT
                        activeChildKey = null
                        parentKey = null
                        commitInFlightKey = null
                        swipeEdge = BackEventCompat.EDGE_NONE
                    }
                } catch (_: CancellationException) {
                    // Superseded by re-open or reset.
                }
            }
            onCommit()
        } catch (cancelled: CancellationException) {
            if (generation == gestureGen) {
                if (disableAnimations) {
                    phase = SharedAxisChannelPhase.IDLE_CHILD
                    swipeEdge = BackEventCompat.EDGE_NONE
                    progressAnimatable.snapTo(1f)
                } else {
                    val recoveryGen = ++generation
                    val currentProgress = PredictiveBackMath.clampProgress(progressAnimatable.value)
                    val cancelMs = PredictiveBackMath.resolveCancelDurationMillis(
                        releaseProgress = currentProgress,
                        disableAnimations = false,
                    )
                    activeJob?.cancel()
                    activeJob = scope.launch {
                        try {
                            if (cancelMs > 0) {
                                progressAnimatable.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = cancelMs,
                                        easing = FastOutSlowInEasing,
                                    ),
                                )
                            } else {
                                progressAnimatable.snapTo(0f)
                            }
                            if (generation == recoveryGen) {
                                phase = SharedAxisChannelPhase.IDLE_CHILD
                                swipeEdge = BackEventCompat.EDGE_NONE
                            }
                        } catch (_: CancellationException) {
                            // Superseded by another gesture or navigation.
                        }
                    }
                }
            }
            throw cancelled
        }
    }
}

@Composable
fun rememberSharedAxisTransitionChannel(): SharedAxisTransitionChannel {
    val scope = rememberCoroutineScope()
    return remember(scope) { SharedAxisTransitionChannel(scope) }
}

private fun GraphicsLayerScope.applySharedAxisLayerTransform(
    translationXPx: Float,
    layerAlpha: Float,
) {
    translationX = translationXPx
    alpha = layerAlpha
    scaleX = 1f
    scaleY = 1f
    compositingStrategy = if (layerAlpha in 0.001f..0.999f) {
        CompositingStrategy.Offscreen
    } else {
        CompositingStrategy.Auto
    }
}

/**
 * Render-phase transform for the underlying root layer (`BaseTabs` + `GlassFloatingNavBar`) during
 * depth 0 <-> 1 Shared Axis X transitions. Keeps `alpha = 1f` across active forward and back
 * transitions while animating horizontal parallax so the underlying surface never flashes.
 */
fun Modifier.sharedAxisParentGraphicsLayer(
    channel: SharedAxisTransitionChannel,
    disableAnimations: Boolean,
): Modifier = graphicsLayer {
    if (disableAnimations) {
        applySharedAxisLayerTransform(translationXPx = 0f, layerAlpha = 1f)
        return@graphicsLayer
    }
    val widthPx = size.width
    val p = channel.progress
    when (channel.phase) {
        SharedAxisChannelPhase.IDLE_PARENT -> {
            applySharedAxisLayerTransform(translationXPx = 0f, layerAlpha = 1f)
        }
        SharedAxisChannelPhase.FORWARD_TO_CHILD -> {
            applySharedAxisLayerTransform(
                translationXPx = PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(
                    progress = p,
                    widthPx = widthPx,
                    forward = true,
                    disableAnimations = false,
                ),
                layerAlpha = PredictiveBackMath.resolveSharedAxisParentAlpha(p, disableAnimations = false),
            )
        }
        SharedAxisChannelPhase.IDLE_CHILD -> {
            applySharedAxisLayerTransform(translationXPx = 0f, layerAlpha = 0f)
        }
        SharedAxisChannelPhase.BACK_TO_PARENT -> {
            applySharedAxisLayerTransform(
                translationXPx = PredictiveBackMath.resolveSharedAxisIncomingTranslationX(
                    progress = p,
                    widthPx = widthPx,
                    forward = false,
                    disableAnimations = false,
                ),
                layerAlpha = PredictiveBackMath.resolveSharedAxisParentAlpha(p, disableAnimations = false),
            )
        }
    }
}

/**
 * Render-phase transform for a Shared Axis X overlay layer acting as child on [channel] and
 * optionally as parent to a nested child on [subChannel]. Uses [CompositingStrategy.Offscreen]
 * during intermediate alphas so gradients and child surfaces composite flatly without brightness
 * spikes.
 */
fun Modifier.sharedAxisChildOverlayGraphicsLayer(
    channel: SharedAxisTransitionChannel,
    childKey: Any,
    visible: Boolean,
    subChannel: SharedAxisTransitionChannel?,
    disableAnimations: Boolean,
): Modifier = graphicsLayer {
    if (disableAnimations) {
        applySharedAxisLayerTransform(translationXPx = 0f, layerAlpha = 1f)
        return@graphicsLayer
    }
    val widthPx = size.width

    if (subChannel != null &&
        subChannel.parentKey == childKey &&
        subChannel.phase != SharedAxisChannelPhase.IDLE_PARENT &&
        channel.phase != SharedAxisChannelPhase.BACK_TO_PARENT
    ) {
        val sp = subChannel.progress
        when (subChannel.phase) {
            SharedAxisChannelPhase.FORWARD_TO_CHILD -> {
                applySharedAxisLayerTransform(
                    translationXPx = PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(
                        progress = sp,
                        widthPx = widthPx,
                        forward = true,
                        disableAnimations = false,
                    ),
                    layerAlpha = PredictiveBackMath.resolveSharedAxisParentAlpha(sp, disableAnimations = false),
                )
            }
            SharedAxisChannelPhase.IDLE_CHILD -> {
                applySharedAxisLayerTransform(translationXPx = 0f, layerAlpha = 0f)
            }
            SharedAxisChannelPhase.BACK_TO_PARENT -> {
                applySharedAxisLayerTransform(
                    translationXPx = PredictiveBackMath.resolveSharedAxisIncomingTranslationX(
                        progress = sp,
                        widthPx = widthPx,
                        forward = false,
                        disableAnimations = false,
                    ),
                    layerAlpha = PredictiveBackMath.resolveSharedAxisParentAlpha(sp, disableAnimations = false),
                )
            }
            SharedAxisChannelPhase.IDLE_PARENT -> Unit
        }
        return@graphicsLayer
    }

    if (visible && channel.activeChildKey != childKey) {
        applySharedAxisLayerTransform(
            translationXPx = PredictiveBackMath.resolveSharedAxisIncomingTranslationX(
                progress = 0f,
                widthPx = widthPx,
                forward = true,
                disableAnimations = false,
            ),
            layerAlpha = 0f,
        )
        return@graphicsLayer
    }

    val p = channel.progress
    when (channel.phase) {
        SharedAxisChannelPhase.IDLE_PARENT -> {
            applySharedAxisLayerTransform(translationXPx = 0f, layerAlpha = 0f)
        }
        SharedAxisChannelPhase.FORWARD_TO_CHILD -> {
            applySharedAxisLayerTransform(
                translationXPx = PredictiveBackMath.resolveSharedAxisIncomingTranslationX(
                    progress = p,
                    widthPx = widthPx,
                    forward = true,
                    disableAnimations = false,
                ),
                layerAlpha = PredictiveBackMath.resolveSharedAxisIncomingAlpha(
                    progress = p,
                    disableAnimations = false,
                ),
            )
        }
        SharedAxisChannelPhase.IDLE_CHILD -> {
            applySharedAxisLayerTransform(translationXPx = 0f, layerAlpha = 1f)
        }
        SharedAxisChannelPhase.BACK_TO_PARENT -> {
            applySharedAxisLayerTransform(
                translationXPx = PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(
                    progress = p,
                    widthPx = widthPx,
                    forward = false,
                    disableAnimations = false,
                    swipeEdge = channel.swipeEdge,
                ),
                layerAlpha = PredictiveBackMath.resolveSharedAxisOutgoingAlpha(
                    progress = p,
                    disableAnimations = false,
                ),
            )
        }
    }
}

/**
 * Secondary/detail overlay host using Shared Axis X horizontal motion (`300ms`, `0.10f` horizontal
 * offset) with continuous single-layer crossfades composited flatly over an always-opaque parent
 * layer (`alpha = 1f`) across forward push, tap-back pop, and 1:1 predictive back scrubbing.
 */
@Composable
fun PredictiveBackOverlay(
    visible: Boolean,
    canHandleBack: Boolean,
    childKey: Any,
    channel: SharedAxisTransitionChannel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    parentKey: Any? = null,
    subChannel: SharedAxisTransitionChannel? = null,
    content: @Composable () -> Unit,
) {
    val palette = LocalAppPalette.current
    val latestDisableAnimations by rememberUpdatedState(palette.disableAnimations)
    val latestOnBack by rememberUpdatedState(onBack)
    var hasSyncedVisibility by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (!hasSyncedVisibility) {
            hasSyncedVisibility = true
            if (visible) {
                channel.onChildShown(
                    childKey = childKey,
                    parentKey = parentKey,
                    disableAnimations = latestDisableAnimations,
                )
            }
            return@LaunchedEffect
        }
        if (visible) {
            channel.onChildShown(
                childKey = childKey,
                parentKey = parentKey,
                disableAnimations = latestDisableAnimations,
            )
        } else {
            channel.onChildHidden(
                childKey = childKey,
                disableAnimations = latestDisableAnimations,
            )
        }
    }

    val isClosingThisOverlay = !visible &&
        channel.activeChildKey == childKey &&
        (channel.phase == SharedAxisChannelPhase.IDLE_CHILD ||
            channel.phase == SharedAxisChannelPhase.FORWARD_TO_CHILD ||
            (channel.phase == SharedAxisChannelPhase.BACK_TO_PARENT &&
                channel.progress < 0.999f))
    val shouldRender = visible || isClosingThisOverlay

    if (!shouldRender) return

    Box(modifier = modifier.fillMaxSize()) {
        PredictiveBackHandler(enabled = visible && canHandleBack) { progressFlow ->
            channel.collectBackGesture(
                childKey = childKey,
                progressFlow = progressFlow,
                disableAnimations = latestDisableAnimations,
                onCommit = { latestOnBack() },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .sharedAxisChildOverlayGraphicsLayer(
                    channel = channel,
                    childKey = childKey,
                    visible = visible,
                    subChannel = subChannel,
                    disableAnimations = palette.disableAnimations,
                )
                .background(palette.background),
        ) {
            content()
        }
    }
}

/**
 * Compact render-phase predictive back scrub controller kept untouched for dialogs (`AppDialogs`)
 * and multi-select top bars (`RoutineScreen`, `RoutineCalendarView`).
 */
@Stable
class PredictiveBackScrubState(
    private val scope: CoroutineScope,
) {
    private val progressAnimatable = Animatable(0f)
    private var reboundJob: Job? = null

    var swipeEdge: Int by mutableIntStateOf(BackEventCompat.EDGE_NONE)
        private set

    val progress: Float
        get() = progressAnimatable.value

    suspend fun resetImmediate() {
        reboundJob?.cancel()
        reboundJob = null
        swipeEdge = BackEventCompat.EDGE_NONE
        progressAnimatable.snapTo(0f)
    }

    suspend fun collectGesture(
        progressFlow: Flow<BackEventCompat>,
        disableAnimations: Boolean,
        onCommit: () -> Unit,
    ) {
        reboundJob?.cancel()
        reboundJob = null
        try {
            progressFlow.collect { backEvent ->
                swipeEdge = backEvent.swipeEdge
                progressAnimatable.snapTo(PredictiveBackMath.clampProgress(backEvent.progress))
            }
            onCommit()
        } catch (cancelled: CancellationException) {
            reboundJob?.cancel()
            reboundJob = scope.launch {
                if (disableAnimations) {
                    progressAnimatable.snapTo(0f)
                    swipeEdge = BackEventCompat.EDGE_NONE
                } else {
                    try {
                        progressAnimatable.animateTo(
                            targetValue = 0f,
                            animationSpec = AppMotion.spatialSpec(disableAnimations = false),
                        )
                    } finally {
                        if (!progressAnimatable.isRunning && progressAnimatable.value <= 0.001f) {
                            swipeEdge = BackEventCompat.EDGE_NONE
                        }
                    }
                }
            }
            throw cancelled
        }
    }
}

@Composable
fun rememberPredictiveBackScrubState(): PredictiveBackScrubState {
    val scope = rememberCoroutineScope()
    return remember(scope) { PredictiveBackScrubState(scope) }
}

/**
 * Applies subtle render-phase feedback (`scale` + `alpha`) for compact selection bars or dialogs
 * during predictive back scrub.
 */
fun Modifier.predictiveBackCompactGraphicsLayer(
    scrubState: PredictiveBackScrubState,
    disableAnimations: Boolean,
    minScale: Float = AppMotion.PREDICTIVE_BACK_COMPACT_MIN_SCALE,
    minAlpha: Float = AppMotion.PREDICTIVE_BACK_SELECTION_MIN_ALPHA,
    maxShiftPx: Float = 0f,
): Modifier = graphicsLayer {
    if (disableAnimations) {
        scaleX = 1f
        scaleY = 1f
        translationX = 0f
        alpha = 1f
        return@graphicsLayer
    }
    val p = scrubState.progress
    if (p <= 0.001f) {
        scaleX = 1f
        scaleY = 1f
        translationX = 0f
        alpha = 1f
        return@graphicsLayer
    }
    val scale = PredictiveBackMath.resolveScale(
        progress = p,
        disableAnimations = false,
        minScale = minScale,
    )
    scaleX = scale
    scaleY = scale
    alpha = PredictiveBackMath.resolveAlpha(
        progress = p,
        disableAnimations = false,
        minAlpha = minAlpha,
    )
    translationX = if (maxShiftPx > 0f) {
        PredictiveBackMath.resolveTranslationX(
            progress = p,
            swipeEdge = scrubState.swipeEdge,
            maxShiftPx = maxShiftPx,
            disableAnimations = false,
        )
    } else {
        0f
    }
}
