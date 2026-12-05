package com.obhirup.attendease.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized motion tokens and transition helpers, combining:
 * - Mornye / Material 3 Expressive springs for Pager, Lens, overscroll rebound, and sheets
 * - Capy Reader (`jocmp/capyreader`) Material Shared Axis X motion (`300ms`, `0.10f` horizontal
 *   slide offset, `0.35f` asymmetric fade threshold) for sub-screen overlay navigation & back
 *
 * When [disableAnimations] is `true`, every animation spec, duration, and transition resolves to
 * instant zero-duration motion ([snap], `0`, [EnterTransition.None], [ExitTransition.None]).
 */
object AppMotion {
    /** Expressive spatial damping ratio for movement, pager, and lens settle. */
    const val SPATIAL_DAMPING_RATIO: Float = 0.80f

    /** Expressive spatial stiffness for movement, pager, and lens settle. */
    const val SPATIAL_STIFFNESS: Float = 380f

    /** Snappier expressive spatial spring damping ratio for compact controls. */
    const val FAST_SPATIAL_DAMPING_RATIO: Float = 0.60f

    /** Snappier expressive spatial spring stiffness for compact controls. */
    const val FAST_SPATIAL_STIFFNESS: Float = 800f

    /** Critically damped effects damping ratio (never overshoots opacity or color). */
    const val EFFECTS_DAMPING_RATIO: Float = 1.0f

    /** Crisp effects spring stiffness matching M3 Expressive defaultEffectsSpec. */
    const val EFFECTS_STIFFNESS: Float = 1600f

    /** Short tween duration for restrained effects crossfades. */
    const val EFFECTS_TWEEN_MS: Int = 150

    /** Subtle scale-lift reference token. */
    const val FORWARD_OPEN_INITIAL_SCALE: Float = 0.94f

    /** Capy Reader `Motion.DefaultMotionDuration` (`300ms`) for Shared Axis X transitions. */
    const val SHARED_AXIS_X_DURATION_MS: Int = 300

    /** Capy Reader `MaterialSharedAxis.ProgressThreshold` (`0.35f`) splitting outgoing/incoming fades. */
    const val SHARED_AXIS_PROGRESS_THRESHOLD: Float = 0.35f

    /** Capy Reader outgoing fade duration (`300 * 0.35 = 105ms`, `delay = 0`). */
    const val SHARED_AXIS_OUTGOING_MS: Int = (SHARED_AXIS_X_DURATION_MS * SHARED_AXIS_PROGRESS_THRESHOLD).toInt()

    /** Capy Reader incoming fade duration (`300 - 105 = 195ms`, `delay = 105`). */
    const val SHARED_AXIS_INCOMING_MS: Int = SHARED_AXIS_X_DURATION_MS - SHARED_AXIS_OUTGOING_MS

    /** Capy Reader `PANE_OFFSET_FACTOR` / `INITIAL_OFFSET_FACTOR` (`10%` of pane width). */
    const val SHARED_AXIS_OFFSET_FACTOR: Float = 0.10f

    /** Capy Reader `Motion.DefaultSlideDistance` (`30.dp`). */
    val SHARED_AXIS_SLIDE_DISTANCE: Dp = 30.dp

    /** Fast, restrained crossfade duration for inline minimal-back UI crossfades (`140ms`). */
    const val MINIMAL_BACK_DURATION_MS: Int = 140

    /** Asymptotic rubber-band maximum vertical overscroll deflection. */
    val OVERSCROLL_MAX_OFFSET: Dp = 60.dp

    /** Velocity-seeded spring rebound damping ratio on overscroll release/fling. */
    const val OVERSCROLL_REBOUND_DAMPING_RATIO: Float = 0.75f

    /** Velocity-seeded spring rebound stiffness on overscroll release/fling. */
    const val OVERSCROLL_REBOUND_STIFFNESS: Float = 380f

    /** Subtle minimum scale during predictive back scrub on dialogs and selection bars. */
    const val PREDICTIVE_BACK_COMPACT_MIN_SCALE: Float = 0.94f

    /** Minimum alpha during predictive back scrub on selection indicators/bars. */
    const val PREDICTIVE_BACK_SELECTION_MIN_ALPHA: Float = 0.72f

    private val ExpressiveScheme: MotionScheme = MotionScheme.expressive()

    private object SnapMotionScheme : MotionScheme {
        override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
        override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
        override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
        override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
        override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
        override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
    }

    /**
     * Returns Material 3 [MotionScheme.expressive] when animations are enabled, or a [snap]-only
     * scheme when [disableAnimations] is `true`.
     */
    fun motionScheme(disableAnimations: Boolean = false): MotionScheme =
        if (disableAnimations) SnapMotionScheme else ExpressiveScheme

    /**
     * Resolves [normalMillis] to `0` when [disableAnimations] is `true`.
     */
    fun durationMillis(
        disableAnimations: Boolean = false,
        normalMillis: Int,
    ): Int = if (disableAnimations) 0 else normalMillis

    /**
     * Expressive spatial spring (`dampingRatio = 0.80f`, `stiffness = 380f`) for spatial movement,
     * or [snap] when [disableAnimations] is `true`.
     */
    fun <T> spatialSpec(
        disableAnimations: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = when {
        disableAnimations -> snap()
        visibilityThreshold == null -> ExpressiveScheme.defaultSpatialSpec()
        else -> spring(
            dampingRatio = SPATIAL_DAMPING_RATIO,
            stiffness = SPATIAL_STIFFNESS,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /**
     * Fast expressive spatial spring (`dampingRatio = 0.60f`, `stiffness = 800f`) for compact
     * interactive elements, or [snap] when [disableAnimations] is `true`.
     */
    fun <T> fastSpatialSpec(
        disableAnimations: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = when {
        disableAnimations -> snap()
        visibilityThreshold == null -> ExpressiveScheme.fastSpatialSpec()
        else -> spring(
            dampingRatio = FAST_SPATIAL_DAMPING_RATIO,
            stiffness = FAST_SPATIAL_STIFFNESS,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /**
     * Critically damped effects spring (`dampingRatio = 1.0f`, never overshoots) for opacity and
     * color transitions, or [snap] when [disableAnimations] is `true`.
     */
    fun <T> effectsSpec(
        disableAnimations: Boolean = false,
    ): FiniteAnimationSpec<T> = if (disableAnimations) {
        snap()
    } else {
        ExpressiveScheme.defaultEffectsSpec()
    }

    /**
     * Crisp short tween for opacity/color changes where deterministic duration is preferred, or
     * [snap] when [disableAnimations] is `true`.
     */
    fun <T> effectsTweenSpec(
        disableAnimations: Boolean = false,
        normalMillis: Int = EFFECTS_TWEEN_MS,
    ): FiniteAnimationSpec<T> = if (disableAnimations) {
        snap()
    } else {
        tween(durationMillis = normalMillis, easing = FastOutSlowInEasing)
    }

    /**
     * Spring spec for vertical overscroll rebound (`dampingRatio = 0.75f`), or [snap] when
     * [disableAnimations] is `true`.
     */
    fun overscrollReboundSpec(
        disableAnimations: Boolean = false,
        visibilityThresholdPx: Float = 0.5f,
    ): FiniteAnimationSpec<Float> = if (disableAnimations) {
        snap()
    } else {
        spring(
            dampingRatio = OVERSCROLL_REBOUND_DAMPING_RATIO,
            stiffness = OVERSCROLL_REBOUND_STIFFNESS,
            visibilityThreshold = visibilityThresholdPx,
        )
    }

    private val SharedAxisForwardOffsetX: (Int) -> Int = { width ->
        (width * SHARED_AXIS_OFFSET_FACTOR).toInt()
    }

    private val SharedAxisBackwardOffsetX: (Int) -> Int = { width ->
        -(width * SHARED_AXIS_OFFSET_FACTOR).toInt()
    }

    private val SharedAxisForwardEnter: EnterTransition = slideInHorizontally(
        animationSpec = tween(
            durationMillis = SHARED_AXIS_X_DURATION_MS,
            easing = FastOutSlowInEasing,
        ),
        initialOffsetX = SharedAxisForwardOffsetX,
    ) + fadeIn(
        animationSpec = tween(
            durationMillis = SHARED_AXIS_X_DURATION_MS,
            delayMillis = 0,
            easing = FastOutSlowInEasing,
        ),
    )

    private val SharedAxisPopEnter: EnterTransition = slideInHorizontally(
        animationSpec = tween(
            durationMillis = SHARED_AXIS_X_DURATION_MS,
            easing = FastOutSlowInEasing,
        ),
        initialOffsetX = SharedAxisBackwardOffsetX,
    )

    private val SharedAxisForwardExit: ExitTransition = slideOutHorizontally(
        animationSpec = tween(
            durationMillis = SHARED_AXIS_X_DURATION_MS,
            easing = FastOutSlowInEasing,
        ),
        targetOffsetX = SharedAxisBackwardOffsetX,
    )

    private val SharedAxisPopExit: ExitTransition = slideOutHorizontally(
        animationSpec = tween(
            durationMillis = SHARED_AXIS_X_DURATION_MS,
            easing = FastOutSlowInEasing,
        ),
        targetOffsetX = SharedAxisForwardOffsetX,
    ) + fadeOut(
        animationSpec = tween(
            durationMillis = SHARED_AXIS_X_DURATION_MS,
            delayMillis = 0,
            easing = FastOutSlowInEasing,
        ),
    )

    /**
     * Horizontal Shared Axis X enter transition: incoming overlay slides `+10% -> 0` and fades
     * continuously (`0f -> 1f`, `300ms`, zero delay gap) on forward open, while returning parent
     * slides `-10% -> 0` at constant opaque `alpha = 1f` on pop/back.
     */
    fun sharedAxisXEnter(
        forward: Boolean,
        disableAnimations: Boolean = false,
    ): EnterTransition = when {
        disableAnimations -> EnterTransition.None
        forward -> SharedAxisForwardEnter
        else -> SharedAxisPopEnter
    }

    /**
     * Horizontal Shared Axis X exit transition: outgoing parent slides `0 -> -10%` at opaque
     * `alpha = 1f` on forward push, while outgoing overlay slides `0 -> +10%` and fades
     * continuously (`1f -> 0f`, `300ms`) on back/pop.
     */
    fun sharedAxisXExit(
        forward: Boolean,
        disableAnimations: Boolean = false,
    ): ExitTransition = when {
        disableAnimations -> ExitTransition.None
        forward -> SharedAxisForwardExit
        else -> SharedAxisPopExit
    }

    /** Shared Axis X [ContentTransform] matching Capy Reader navigation specs. */
    fun sharedAxisXContentTransform(
        forward: Boolean,
        disableAnimations: Boolean = false,
    ): ContentTransform =
        sharedAxisXEnter(forward = forward, disableAnimations = disableAnimations) togetherWith
            sharedAxisXExit(forward = forward, disableAnimations = disableAnimations)

    /** Forward-open enter transition (`sharedAxisXEnter(forward = true)`). */
    fun forwardOpenEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition = sharedAxisXEnter(forward = true, disableAnimations = disableAnimations)

    /** Forward-open exit transition (`sharedAxisXExit(forward = true)`). */
    fun forwardOpenExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = sharedAxisXExit(forward = true, disableAnimations = disableAnimations)

    /** Capy Reader `popTransitionSpec` incoming enter (`sharedAxisXEnter(forward = false)`). */
    fun popEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition = sharedAxisXEnter(forward = false, disableAnimations = disableAnimations)

    /** Capy Reader `popTransitionSpec` outgoing exit (`sharedAxisXExit(forward = false)`). */
    fun popExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = sharedAxisXExit(forward = false, disableAnimations = disableAnimations)

    /**
     * Minimal-back enter transition: fast, restrained crossfade (`140ms`, no zoom or slide), or
     * [EnterTransition.None] when [disableAnimations] is `true`.
     */
    fun minimalBackEnterTransition(
        disableAnimations: Boolean = false,
    ): EnterTransition {
        if (disableAnimations) return EnterTransition.None
        return fadeIn(
            animationSpec = effectsTweenSpec(
                disableAnimations = false,
                normalMillis = MINIMAL_BACK_DURATION_MS,
            ),
        )
    }

    /**
     * Minimal-back exit transition: fast, restrained crossfade (`140ms`, no zoom or slide), or
     * [ExitTransition.None] when [disableAnimations] is `true`.
     */
    fun minimalBackExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition {
        if (disableAnimations) return ExitTransition.None
        return fadeOut(
            animationSpec = effectsTweenSpec(
                disableAnimations = false,
                normalMillis = MINIMAL_BACK_DURATION_MS,
            ),
        )
    }

    /**
     * Non-gesture overlay tap-back exit transition matching Capy Reader `popExitTransition`
     * (`sharedAxisXExit(forward = false)`), or [ExitTransition.None] when [disableAnimations] is `true`.
     */
    fun tapBackExitTransition(
        disableAnimations: Boolean = false,
    ): ExitTransition = popExitTransition(disableAnimations = disableAnimations)

    /** Forward-open [ContentTransform] pairing [forwardOpenEnterTransition] and [forwardOpenExitTransition]. */
    fun forwardOpenContentTransform(
        disableAnimations: Boolean = false,
    ): ContentTransform =
        forwardOpenEnterTransition(disableAnimations) togetherWith
            forwardOpenExitTransition(disableAnimations)

    /** Minimal-back [ContentTransform] pairing [minimalBackEnterTransition] and [minimalBackExitTransition]. */
    fun minimalBackContentTransform(
        disableAnimations: Boolean = false,
    ): ContentTransform =
        minimalBackEnterTransition(disableAnimations) togetherWith
            minimalBackExitTransition(disableAnimations)
}
