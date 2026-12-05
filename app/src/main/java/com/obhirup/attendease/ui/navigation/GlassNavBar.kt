package com.obhirup.attendease.ui.navigation

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.state.AppTab
import com.obhirup.attendease.ui.theme.AppMotion
import com.obhirup.attendease.ui.theme.LocalAppPalette
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

private data class NavTabSpec(
    val tab: AppTab,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector,
)

private val NavTabSpecs = listOf(
    NavTabSpec(
        tab = AppTab.DAILY,
        unselectedIcon = Icons.Outlined.CheckCircle,
        selectedIcon = Icons.Filled.CheckCircle,
    ),
    NavTabSpec(
        tab = AppTab.ROUTINE,
        unselectedIcon = Icons.Outlined.CalendarToday,
        selectedIcon = Icons.Filled.CalendarToday,
    ),
    NavTabSpec(
        tab = AppTab.DASHBOARD,
        unselectedIcon = Icons.Outlined.Analytics,
        selectedIcon = Icons.Filled.Analytics,
    ),
    NavTabSpec(
        tab = AppTab.SETTINGS,
        unselectedIcon = Icons.Outlined.Settings,
        selectedIcon = Icons.Filled.Settings,
    ),
)

private val YtxNavHeight = 64.dp
private val YtxNavCapsuleHeight = 56.dp
private val YtxNavCornerRadius = 32.dp
private val YtxNavMaxWidth = 384.dp
private val YtxNavLift = 10.dp

private val NavCapsuleShape = Capsule()
private val NavPillShape = RoundedCornerShape(YtxNavCornerRadius)
private val ZeroHighlight = Highlight.Default.copy(alpha = 0f)
private val ZeroShadow = Shadow(alpha = 0f)
private val ZeroInnerShadow = InnerShadow(radius = 0.dp, alpha = 0f)

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

/**
 * Resolves the clamped fractional page index `[0f, (tabCount - 1).toFloat()]` from pager state.
 */
fun resolveClampedPagerFraction(
    currentPage: Int,
    currentPageOffsetFraction: Float,
    tabCount: Int,
): Float {
    if (tabCount <= 1) return 0f
    val maxIndex = (tabCount - 1).toFloat()
    val raw = currentPage.toFloat() + currentPageOffsetFraction
    return if (raw.isFinite()) raw.coerceIn(0f, maxIndex) else 0f
}

/**
 * Advances and clamps a horizontal lens drag delta across nav slots (`dx / slotWidth`) into
 * `[0f, (tabCount - 1).toFloat()]`.
 */
fun clampDragPageFraction(
    currentFraction: Float,
    deltaPx: Float,
    slotWidthPx: Float,
    tabCount: Int,
    isLtr: Boolean = true,
): Float {
    if (tabCount <= 1) return 0f
    val maxIndex = (tabCount - 1).toFloat()
    val base = if (currentFraction.isFinite()) currentFraction.coerceIn(0f, maxIndex) else 0f
    if (!deltaPx.isFinite() || !slotWidthPx.isFinite() || slotWidthPx <= 0f) return base
    val orientedDelta = if (isLtr) deltaPx else -deltaPx
    val next = base + (orientedDelta / slotWidthPx)
    return if (next.isFinite()) next.coerceIn(0f, maxIndex) else base
}

/**
 * Resolves the target page `[0, tabCount - 1]` on drag release using the current fractional page
 * position and horizontal fling velocity.
 */
fun resolveTargetPageForRelease(
    currentPageFraction: Float,
    velocityPxPerSec: Float,
    slotWidthPx: Float,
    tabCount: Int,
    isLtr: Boolean = true,
    flingVelocityThresholdSlotsPerSec: Float = 1.8f,
    velocityProjectionSeconds: Float = 0.09f,
): Int {
    if (tabCount <= 1) return 0
    val maxIndex = tabCount - 1
    val clampedFraction = if (currentPageFraction.isFinite()) {
        currentPageFraction.coerceIn(0f, maxIndex.toFloat())
    } else {
        0f
    }
    val safeSlotWidth = if (slotWidthPx.isFinite() && slotWidthPx > 0f) slotWidthPx else 1f
    val rawVelocity = if (velocityPxPerSec.isFinite()) velocityPxPerSec else 0f
    val orientedVelocity = if (isLtr) rawVelocity else -rawVelocity
    val velocitySlotsPerSec = orientedVelocity / safeSlotWidth

    val target = when {
        velocitySlotsPerSec >= flingVelocityThresholdSlotsPerSec -> {
            val projected = (clampedFraction + velocitySlotsPerSec * velocityProjectionSeconds)
                .coerceIn(0f, maxIndex.toFloat())
            val stepNext = ceil((clampedFraction - 0.01f).toDouble()).toInt()
            maxOf(stepNext, projected.roundToInt())
        }
        velocitySlotsPerSec <= -flingVelocityThresholdSlotsPerSec -> {
            val projected = (clampedFraction + velocitySlotsPerSec * velocityProjectionSeconds)
                .coerceIn(0f, maxIndex.toFloat())
            val stepPrev = floor((clampedFraction + 0.01f).toDouble()).toInt()
            minOf(stepPrev, projected.roundToInt())
        }
        else -> clampedFraction.roundToInt()
    }
    return target.coerceIn(0, maxIndex)
}

/**
 * Resolves the centered continuous page fraction `[0f, (tabsCount - 1).toFloat()]` from a
 * pointer's absolute [pointerX] coordinate inside the nav bar, mirroring cleanly in RTL layouts.
 */
fun resolveAbsolutePointerPageFraction(
    pointerX: Float,
    tabWidthPx: Float,
    tabsCount: Int,
    isRtl: Boolean = false,
    horizontalPaddingPx: Float = 0f,
): Float {
    if (tabsCount <= 1) return 0f
    val maxIndex = (tabsCount - 1).toFloat()
    if (!pointerX.isFinite() || !tabWidthPx.isFinite() || tabWidthPx <= 0f) return 0f
    val safePadding = if (horizontalPaddingPx.isFinite() && horizontalPaddingPx > 0f) {
        horizontalPaddingPx
    } else {
        0f
    }
    val trackWidth = tabWidthPx * tabsCount.toFloat()
    val localX = (pointerX - safePadding).coerceIn(0f, trackWidth)
    val orientedX = if (isRtl) trackWidth - localX else localX
    return ((orientedX / tabWidthPx) - 0.5f).coerceIn(0f, maxIndex)
}

/**
 * Advances [currentFraction] smoothly toward [targetFraction] across a frame step [deltaTimeSeconds]
 * during remote hold/drag catch-up glide, snapping immediately when [instant] is `true` or once
 * within [snapEpsilon].
 */
fun stepCatchUpPageFraction(
    currentFraction: Float,
    targetFraction: Float,
    deltaTimeSeconds: Float,
    instant: Boolean = false,
    timeConstantSeconds: Float = 0.045f,
    snapEpsilon: Float = 0.003f,
): Float {
    val safeTarget = if (targetFraction.isFinite()) targetFraction else 0f
    if (instant) return safeTarget
    val safeCurrent = if (currentFraction.isFinite()) currentFraction else safeTarget
    val diff = safeTarget - safeCurrent
    if (abs(diff) <= snapEpsilon) return safeTarget
    val dt = if (deltaTimeSeconds.isFinite()) deltaTimeSeconds.coerceIn(0.001f, 0.050f) else 0.016f
    val tau = if (timeConstantSeconds.isFinite() && timeConstantSeconds > 0f) {
        timeConstantSeconds
    } else {
        0.045f
    }
    val factor = (1f - exp(-dt / tau)).coerceIn(0f, 1f)
    val next = safeCurrent + diff * factor
    return if (abs(safeTarget - next) <= snapEpsilon) safeTarget else next
}

/**
 * Pure slot lookup for horizontal drag gestures inside the floating pill nav bar.
 * Maps pointer X within usable bar width cleanly across all tabs [0, tabCount - 1]
 * so dragging right or out-of-bounds always resolves unambiguously to a valid slot.
 */
fun resolveTabIndexForDrag(
    pointerX: Float,
    barWidthPx: Float,
    horizontalPaddingPx: Float,
    tabCount: Int,
    isLtr: Boolean = true,
): Int {
    if (tabCount <= 1) return 0
    val usableWidth = (barWidthPx - 2f * horizontalPaddingPx).coerceAtLeast(1f)
    val clampedLocal = (pointerX - horizontalPaddingPx).coerceIn(0f, usableWidth)
    val orientedX = if (isLtr) clampedLocal else (usableWidth - clampedLocal)
    val slotWidth = usableWidth / tabCount.toFloat()
    return kotlin.math.floor(orientedX / slotWidth).toInt().coerceIn(0, tabCount - 1)
}

/**
 * Pure continuous sliding capsule position [0f, (tabCount - 1).toFloat()] tracking pointer X.
 */
fun resolveCapsulePositionForDrag(
    pointerX: Float,
    barWidthPx: Float,
    horizontalPaddingPx: Float,
    tabCount: Int,
    isLtr: Boolean = true,
): Float {
    if (tabCount <= 1) return 0f
    val usableWidth = (barWidthPx - 2f * horizontalPaddingPx).coerceAtLeast(1f)
    val clampedLocal = (pointerX - horizontalPaddingPx).coerceIn(0f, usableWidth)
    val orientedX = if (isLtr) clampedLocal else (usableWidth - clampedLocal)
    val slotWidth = usableWidth / tabCount.toFloat()
    return ((orientedX / slotWidth) - 0.5f).coerceIn(0f, (tabCount - 1).toFloat())
}

private fun View.navHaptic(durationMs: Long = 12L, amplitude: Int = 120) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    val done = vibrator?.hasVibrator() == true && runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
        }
    }.isSuccess
    if (!done) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

/**
 * Progressive bottom blur + darkening scrim anchored behind [GlassFloatingNavBar].
 * Completely bypassed when `disableTranslucency == true`.
 */
@Composable
fun BottomNavProgressiveScrim(
    hazeState: HazeState?,
    isNavBarVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    if (palette.disableTranslucency) return

    val navInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val targetHeight = if (isNavBarVisible) navInsetBottom + 102.dp else navInsetBottom + 20.dp
    val targetAlpha = if (isNavBarVisible) 1f else 0.50f

    val scrimHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = AppMotion.spatialSpec(
            disableAnimations = palette.disableAnimations,
        ),
        label = "NavBarScrimHeight",
    )
    val scrimAlphaState = animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = AppMotion.effectsTweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = AppMotion.MINIMAL_BACK_DURATION_MS,
        ),
        label = "NavBarScrimAlpha",
    )

    val hazeInput = remember(hazeState) { hazeState?.let { HazeInput.Sources(state = it) } }
    val hazeStyle = remember(palette.background) {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(16.dp)
            noiseFactor(0f)
            backgroundColor(palette.background)
            progressive(
                HazeProgressive.verticalGradient(
                    startIntensity = 0f,
                    endIntensity = 1f,
                ),
            )
        }
    }
    val blurModifier = remember(hazeInput, hazeStyle) {
        if (hazeInput != null) {
            Modifier.hazeBlur(
                input = hazeInput,
                style = hazeStyle,
            )
        } else {
            Modifier
        }
    }
    val scrimBrush = remember(palette.navBarScrimMid, palette.navBarScrimBottom) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.45f to palette.navBarScrimMid,
            1.0f to palette.navBarScrimBottom,
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(scrimHeight)
            .graphicsLayer { alpha = scrimAlphaState.value }
            .then(blurModifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush = scrimBrush),
        )
    }
}

/**
 * Floating pill navigation bar supporting orthogonal Focus toggles and 1:1 [PagerState] coupling:
 * - Renders YTXTube liquid glass (`drawBackdrop` vibrancy/blur/lens on API 33+, Haze fallback on API 26-32)
 *   when `disableTranslucency == false`, and an opaque solid surface pill when `disableTranslucency == true`.
 * - Reads `pagerState.currentPage + pagerState.currentPageOffsetFraction` strictly in `graphicsLayer`
 *   and draw-phase modifiers so zero per-frame recomposition occurs during 120Hz lens glide.
 */
@Composable
fun GlassFloatingNavBar(
    pagerState: PagerState,
    hideLabels: Boolean,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val capsuleShape = NavCapsuleShape
    val pillShape = NavPillShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, bottom = YtxNavLift),
        contentAlignment = Alignment.Center,
    ) {
        val tabsCount = NavTabSpecs.size
        val translucencyEnabled = !palette.disableTranslucency
        val animationsEnabled = palette.animationsEnabled
        val activeBackdrop = backdrop?.takeIf { translucencyEnabled && isRuntimeShaderSupported() }

        val outerFillColor = if (translucencyEnabled) {
            palette.glassNavFill
        } else {
            palette.surface
        }
        val crispBorderColor = when {
            !translucencyEnabled -> palette.border
            palette.monochromeMode -> palette.border
            palette.amoledMode -> palette.glassNavRimTop
            else -> palette.glassNavRimBottom
        }

        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = YtxNavMaxWidth)
                .fillMaxWidth()
                .testTag("floating_nav_bar"),
            contentAlignment = Alignment.CenterStart,
        ) {
            val density = LocalDensity.current
            val barWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val horizontalPadPx = with(density) { 4f.dp.toPx() }
            val maxPanelOffsetPx = with(density) { 4f.dp.toPx() }
            val tabWidth = ((barWidthPx - 2f * horizontalPadPx).coerceAtLeast(1f)) / tabsCount

            val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
            val animationScope = rememberCoroutineScope()
            val view = LocalView.current

            val latestOnSelectTab by rememberUpdatedState(onSelectTab)
            val latestAnimationsEnabled by rememberUpdatedState(animationsEnabled)
            val latestTranslucencyEnabled by rememberUpdatedState(translucencyEnabled)

            val lensController = remember(pagerState, animationScope, tabsCount) {
                LiquidLensController(
                    pagerState = pagerState,
                    tabCount = tabsCount,
                    animationScope = animationScope,
                    initialAnimationsEnabled = animationsEnabled,
                    initialIsLtr = isLtr,
                    initialBarWidthPx = barWidthPx,
                    initialTabWidthPx = tabWidth,
                    initialHorizontalPaddingPx = horizontalPadPx,
                    onTabCommitted = { index ->
                        latestOnSelectTab(NavTabSpecs[index.coerceIn(0, tabsCount - 1)].tab)
                    },
                    onSlotCrossedHaptic = { view.navHaptic(16L, 170) },
                    onDragEndedHaptic = { view.navHaptic(20L, 190) },
                )
            }

            SideEffect {
                lensController.animationsEnabled = animationsEnabled
                lensController.isLtr = isLtr
                lensController.barWidthPx = barWidthPx
                lensController.tabWidthPx = tabWidth
                lensController.horizontalPaddingPx = horizontalPadPx
            }

            val interactiveHighlight = remember(animationScope, pagerState, tabsCount, isLtr, maxPanelOffsetPx) {
                InteractiveHighlight(
                    animationScope = animationScope,
                    enableEffects = translucencyEnabled,
                    enableAnimations = animationsEnabled,
                    position = { size, _ ->
                        val activeTabW = ((size.width - 2f * horizontalPadPx).coerceAtLeast(1f)) / tabsCount
                        val lensFraction = resolveClampedPagerFraction(
                            currentPage = pagerState.currentPage,
                            currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                            tabCount = tabsCount,
                        )
                        val panelDx = lensController.panelOffsetPx(maxPanelOffsetPx)
                        Offset(
                            if (isLtr) (lensFraction + 0.5f) * activeTabW + panelDx
                            else size.width - (lensFraction + 0.5f) * activeTabW + panelDx,
                            size.height / 2f,
                        )
                    },
                )
            }

            SideEffect {
                interactiveHighlight.enableEffects = latestTranslucencyEnabled
                interactiveHighlight.enableAnimations = latestAnimationsEnabled
            }

            val pillHazeInput = remember(hazeState) { hazeState?.let { HazeInput.Sources(state = it) } }
            val pillHazeStyle = remember(palette.background, pillShape) {
                HazeBlurStyle {
                    blurEnabled(true)
                    blurRadius(8.dp)
                    noiseFactor(0f)
                    backgroundColor(palette.background)
                    blurredEdgeTreatment(BlurredEdgeTreatment(pillShape))
                }
            }
            val pillHazeModifier = remember(pillHazeInput, pillHazeStyle) {
                if (pillHazeInput != null) {
                    Modifier.hazeBlur(
                        input = pillHazeInput,
                        style = pillHazeStyle,
                    )
                } else {
                    Modifier
                }
            }
            val pillSheenBrush = remember(palette.glassNavSheenTop) {
                Brush.verticalGradient(
                    0f to palette.glassNavSheenTop,
                    0.55f to Color.Transparent,
                    1f to Color.Transparent,
                )
            }

            // 1. Clipped pill interior (glass refraction/blur when translucency enabled, solid surface otherwise)
            Box(
                Modifier
                    .graphicsLayer {
                        translationX = lensController.panelOffsetPx(maxPanelOffsetPx)
                    }
                    .height(YtxNavHeight)
                    .fillMaxWidth()
                    .clip(pillShape),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (activeBackdrop != null) {
                                Modifier.drawBackdrop(
                                    backdrop = activeBackdrop,
                                    shape = { pillShape },
                                    effects = {
                                        vibrancy()
                                        blur(8f.dp.toPx())
                                        lens(24f.dp.toPx(), 24f.dp.toPx())
                                    },
                                    highlight = null,
                                    layerBlock = {
                                        if (latestAnimationsEnabled) {
                                            val progress = lensController.pressProgress
                                            val scale = lerp(1f, 1f + 12f.dp.toPx() / size.width, progress)
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                    },
                                    onDrawSurface = { drawRect(outerFillColor) },
                                )
                            } else if (translucencyEnabled) {
                                Modifier
                                    .then(pillHazeModifier)
                                    .background(outerFillColor)
                                    .drawBehind { drawRect(pillSheenBrush) }
                            } else {
                                Modifier.background(outerFillColor)
                            },
                        )
                        .then(interactiveHighlight.modifier),
                )

                // Uniform 1.dp anti-aliased border rendered cleanly OUTSIDE backdrop blur/refraction
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            val strokePx = 1.dp.toPx()
                            val halfStroke = strokePx / 2f
                            val radiusPx = (size.height / 2f - halfStroke).coerceAtLeast(0f)
                            drawRoundRect(
                                color = crispBorderColor,
                                topLeft = Offset(halfStroke, halfStroke),
                                size = Size(size.width - strokePx, size.height - strokePx),
                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                style = Stroke(width = strokePx),
                            )
                        },
                )
            }

            // 2. Clamped active tab lens indicator synced 1:1 to PagerState strictly inside graphicsLayer
            Box(
                Modifier
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer {
                        val lensFraction = resolveClampedPagerFraction(
                            currentPage = pagerState.currentPage,
                            currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                            tabCount = tabsCount,
                        )
                        val panelDx = lensController.panelOffsetPx(maxPanelOffsetPx)
                        translationX = if (isLtr) {
                            lensFraction * size.width + panelDx
                        } else {
                            -lensFraction * size.width + panelDx
                        }
                    }
                    .then(
                        if (activeBackdrop != null) {
                            Modifier.drawBackdrop(
                                backdrop = activeBackdrop,
                                shape = { capsuleShape },
                                effects = {
                                    val progress = if (latestAnimationsEnabled) lensController.pressProgress else 0f
                                    vibrancy()
                                    if (progress < 0.999f) blur(8f.dp.toPx() * (1f - progress))
                                    lens(
                                        10f.dp.toPx() * progress,
                                        14f.dp.toPx() * progress,
                                        chromaticAberration = true,
                                    )
                                },
                                highlight = {
                                    val progress = if (latestAnimationsEnabled) lensController.pressProgress else 0f
                                    if (progress <= 0f) ZeroHighlight else Highlight.Default.copy(alpha = progress)
                                },
                                shadow = {
                                    val progress = if (latestAnimationsEnabled) lensController.pressProgress else 0f
                                    if (progress <= 0f) ZeroShadow else Shadow(alpha = progress)
                                },
                                innerShadow = {
                                    val progress = if (latestAnimationsEnabled) lensController.pressProgress else 0f
                                    if (progress <= 0f) ZeroInnerShadow else InnerShadow(
                                        radius = 8f.dp * progress,
                                        alpha = progress,
                                    )
                                },
                                layerBlock = {
                                    if (latestAnimationsEnabled) {
                                        scaleX = lensController.scaleX
                                        scaleY = lensController.scaleY
                                        val velocity = lensController.velocity / 10f
                                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                    }
                                },
                                onDrawSurface = {
                                    val progress = if (latestAnimationsEnabled) lensController.pressProgress else 0f
                                    drawRect(
                                        palette.glassNavCapsuleFill,
                                        alpha = 1f - progress,
                                    )
                                    if (progress > 0f) {
                                        drawRect(palette.popupBackdropScrim.copy(alpha = 0.08f * progress))
                                    }
                                },
                            )
                        } else if (translucencyEnabled) {
                            Modifier
                                .graphicsLayer {
                                    if (latestAnimationsEnabled) {
                                        scaleX = lensController.scaleX
                                        scaleY = lensController.scaleY
                                        val velocity = lensController.velocity / 10f
                                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                    }
                                }
                                .clip(capsuleShape)
                                .background(palette.glassNavCapsuleFill)
                                .border(1.dp, palette.glassNavCapsuleBorder, capsuleShape)
                        } else {
                            Modifier
                                .clip(capsuleShape)
                                .background(palette.solidNavCapsuleFill)
                                .border(1.dp, palette.border, capsuleShape)
                        },
                    )
                    .height(YtxNavCapsuleHeight)
                    .fillMaxWidth(1f / tabsCount),
            )

            // 3. Tab icons and labels on top (drag gestures + interactive highlight, zero sparkle ripple)
            val tabScaleProvider = remember(lensController) {
                {
                    if (latestAnimationsEnabled) {
                        lerp(1f, 1.15f, lensController.pressProgress)
                    } else {
                        1f
                    }
                }
            }
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides tabScaleProvider,
            ) {
                Row(
                    Modifier
                        .graphicsLayer {
                            translationX = lensController.panelOffsetPx(maxPanelOffsetPx)
                        }
                        .then(interactiveHighlight.gestureModifier)
                        .then(lensController.modifier)
                        .height(YtxNavHeight)
                        .fillMaxWidth()
                        .padding(4f.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NavTabSpecs.forEach { spec ->
                        LiquidNavSlot(
                            spec = spec,
                            pagerState = pagerState,
                            tabsCount = tabsCount,
                            hideLabels = hideLabels,
                            onClick = {
                                if (!lensController.isHoldOrDragActive) {
                                    view.navHaptic(12L, 130)
                                    lensController.onSlotTapped(spec.tab.index)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidNavSlot(
    spec: NavTabSpec,
    pagerState: PagerState,
    tabsCount: Int,
    hideLabels: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val scale = LocalLiquidBottomTabScale.current
    val isSelected by remember(pagerState, spec.tab.index, tabsCount) {
        derivedStateOf {
            pagerState.currentPage.coerceIn(0, tabsCount - 1) == spec.tab.index
        }
    }
    val contentColor = if (isSelected) {
        palette.accent
    } else if (palette.disableTranslucency) {
        palette.textSecondary
    } else {
        palette.glassNavInactiveContent
    }
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .clip(NavCapsuleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Tab
                selected = isSelected
                contentDescription = spec.tab.navLabel
            }
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            }
            .padding(horizontal = 4.dp)
            .testTag("nav_slot_${spec.tab.index}"),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = if (isSelected) spec.selectedIcon else spec.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(if (hideLabels) 26.dp else 22.dp),
        )
        if (!hideLabels) {
            Text(
                text = spec.tab.navLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
