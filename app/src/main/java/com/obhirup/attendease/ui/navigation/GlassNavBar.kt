package com.obhirup.attendease.ui.navigation

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import com.obhirup.attendease.ui.theme.LocalAppPalette
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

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

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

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

    val animDuration = if (palette.disableAnimations) 0 else AppTransitions.NAV_BAR_SLIDE_MS
    val scrimHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = animDuration,
        ),
        label = "NavBarScrimHeight",
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = AppTransitions.tweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = animDuration,
        ),
        label = "NavBarScrimAlpha",
    )

    val blurModifier = if (hazeState != null) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(state = hazeState),
            style = HazeBlurStyle {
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
            },
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(scrimHeight)
            .graphicsLayer { alpha = scrimAlpha }
            .then(blurModifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to palette.navBarScrimMid,
                        1.0f to palette.navBarScrimBottom,
                    ),
                ),
        )
    }
}

/**
 * Floating pill navigation bar supporting orthogonal Focus toggles:
 * - Renders YTXTube liquid glass (`drawBackdrop` vibrancy/blur/lens on API 33+, Haze fallback on API 26-32)
 *   when `disableTranslucency == false`, and an opaque solid surface pill when `disableTranslucency == true`.
 * - Runs smooth spring/jelly drag physics when `disableAnimations == false`, or crisp slot snapping
 *   when `disableAnimations == true` — keeping the selector capsule and `activeTab` strictly synchronized
 *   across all drag/tap/out-of-bounds/cancel gestures without Material 3 sparkle ripples.
 */
@Composable
fun GlassFloatingNavBar(
    activeTab: AppTab,
    hideLabels: Boolean,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val capsuleShape = Capsule()
    val pillShape = RoundedCornerShape(YtxNavCornerRadius)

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
            val tabWidth = ((barWidthPx - 2f * horizontalPadPx).coerceAtLeast(1f)) / tabsCount

            val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
            val animationScope = rememberCoroutineScope()
            val view = LocalView.current

            val latestActiveTab by rememberUpdatedState(activeTab)
            val latestOnSelectTab by rememberUpdatedState(onSelectTab)
            val latestBarWidthPx by rememberUpdatedState(barWidthPx)
            val latestAnimationsEnabled by rememberUpdatedState(animationsEnabled)
            val latestTranslucencyEnabled by rememberUpdatedState(translucencyEnabled)

            val offsetAnimation = remember { Animatable(0f) }
            val panelOffset by remember(density, barWidthPx) {
                derivedStateOf {
                    if (!latestAnimationsEnabled) {
                        0f
                    } else {
                        val fraction = (offsetAnimation.value / latestBarWidthPx).fastCoerceIn(-1f, 1f)
                        with(density) {
                            4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                        }
                    }
                }
            }

            var hoveredDragIndex by remember { mutableIntStateOf(activeTab.index) }
            var pendingTargetIndex by remember { mutableIntStateOf(activeTab.index) }
            var isDragging by remember { mutableStateOf(false) }

            val dampedDragAnimation = remember(animationScope, tabsCount, isLtr) {
                DampedDragAnimation(
                    animationScope = animationScope,
                    initialValue = activeTab.index.toFloat(),
                    valueRange = 0f..(tabsCount - 1).toFloat(),
                    visibilityThreshold = 0.001f,
                    initialScale = 1f,
                    pressedScale = 78f / 56f,
                    initialAnimationsEnabled = animationsEnabled,
                    onDragStarted = { position ->
                        isDragging = false
                        hoveredDragIndex = resolveTabIndexForDrag(
                            pointerX = position.x,
                            barWidthPx = latestBarWidthPx,
                            horizontalPaddingPx = horizontalPadPx,
                            tabCount = tabsCount,
                            isLtr = isLtr,
                        )
                    },
                    onDragStopped = { didDrag, endPosition ->
                        val wasDragging = isDragging || didDrag
                        isDragging = false
                        animationScope.launch {
                            if (latestAnimationsEnabled) {
                                offsetAnimation.animateTo(
                                    0f,
                                    spring(1f, 300f, 0.5f),
                                )
                            } else {
                                offsetAnimation.snapTo(0f)
                            }
                        }
                        if (wasDragging) {
                            val resolvedIndex = resolveTabIndexForDrag(
                                pointerX = endPosition.x,
                                barWidthPx = latestBarWidthPx,
                                horizontalPaddingPx = horizontalPadPx,
                                tabCount = tabsCount,
                                isLtr = isLtr,
                            )
                            pendingTargetIndex = resolvedIndex
                            hoveredDragIndex = resolvedIndex
                            view.navHaptic(20L, 190)
                            animateToValue(resolvedIndex.toFloat())
                            if (resolvedIndex != latestActiveTab.index) {
                                latestOnSelectTab(NavTabSpecs[resolvedIndex].tab)
                            }
                        }
                    },
                    onDrag = { rowSize, position, dragAmount ->
                        if (!isDragging) {
                            isDragging = true
                            view.navHaptic(18L, 170)
                        }
                        val activeRowWidth = rowSize.width.toFloat().coerceAtLeast(latestBarWidthPx).coerceAtLeast(1f)
                        val nextSlotIndex = resolveTabIndexForDrag(
                            pointerX = position.x,
                            barWidthPx = activeRowWidth,
                            horizontalPaddingPx = horizontalPadPx,
                            tabCount = tabsCount,
                            isLtr = isLtr,
                        )
                        val capsulePos = resolveCapsulePositionForDrag(
                            pointerX = position.x,
                            barWidthPx = activeRowWidth,
                            horizontalPaddingPx = horizontalPadPx,
                            tabCount = tabsCount,
                            isLtr = isLtr,
                        )
                        updateValue(if (latestAnimationsEnabled) capsulePos else nextSlotIndex.toFloat())
                        if (nextSlotIndex != hoveredDragIndex) {
                            hoveredDragIndex = nextSlotIndex
                            view.navHaptic(16L, 170)
                        }
                        if (latestAnimationsEnabled) {
                            animationScope.launch {
                                offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                            }
                        }
                    },
                )
            }

            SideEffect {
                dampedDragAnimation.animationsEnabled = animationsEnabled
            }

            LaunchedEffect(activeTab.index, animationsEnabled) {
                hoveredDragIndex = activeTab.index
                if (!isDragging && (pendingTargetIndex != activeTab.index || dampedDragAnimation.targetValue != activeTab.index.toFloat() || !animationsEnabled)) {
                    pendingTargetIndex = activeTab.index
                    dampedDragAnimation.animateToValue(activeTab.index.toFloat())
                }
            }

            val interactiveHighlight = remember(animationScope) {
                InteractiveHighlight(
                    animationScope = animationScope,
                    enableEffects = translucencyEnabled,
                    enableAnimations = animationsEnabled,
                    position = { size, _ ->
                        val activeTabW = ((size.width - 2f * horizontalPadPx).coerceAtLeast(1f)) / tabsCount
                        Offset(
                            if (isLtr) (dampedDragAnimation.value + 0.5f) * activeTabW + panelOffset
                            else size.width - (dampedDragAnimation.value + 0.5f) * activeTabW + panelOffset,
                            size.height / 2f,
                        )
                    },
                )
            }

            SideEffect {
                interactiveHighlight.enableEffects = latestTranslucencyEnabled
                interactiveHighlight.enableAnimations = latestAnimationsEnabled
            }

            // 1. Clipped pill interior (glass refraction/blur when translucency enabled, solid surface otherwise)
            Box(
                Modifier
                    .graphicsLayer {
                        translationX = if (animationsEnabled) panelOffset else 0f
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
                                        if (animationsEnabled) {
                                            val progress = dampedDragAnimation.pressProgress
                                            val scale = lerp(1f, 1f + 12f.dp.toPx() / size.width, progress)
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                    },
                                    onDrawSurface = { drawRect(outerFillColor) },
                                )
                            } else if (translucencyEnabled) {
                                val hazeMod = if (hazeState != null) {
                                    Modifier.hazeBlur(
                                        input = HazeInput.Sources(state = hazeState),
                                        style = HazeBlurStyle {
                                            blurEnabled(true)
                                            blurRadius(8.dp)
                                            noiseFactor(0f)
                                            backgroundColor(palette.background)
                                            blurredEdgeTreatment(BlurredEdgeTreatment(pillShape))
                                        },
                                    )
                                } else {
                                    Modifier
                                }
                                Modifier
                                    .then(hazeMod)
                                    .background(outerFillColor)
                                    .drawBehind {
                                        drawRect(
                                            Brush.verticalGradient(
                                                0f to palette.glassNavSheenTop,
                                                0.55f to Color.Transparent,
                                                1f to Color.Transparent,
                                            ),
                                        )
                                    }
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

            // 2. Clamped active tab lens indicator (synced strictly to [0, tabsCount - 1])
            val rawPillPosition = if (animationsEnabled || isDragging) {
                dampedDragAnimation.value
            } else {
                activeTab.index.toFloat()
            }
            val pillPositionX = rawPillPosition.coerceIn(0f, (tabsCount - 1).toFloat())
            val effectivePanelOffset = if (animationsEnabled) panelOffset else 0f

            Box(
                Modifier
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer {
                        translationX =
                            if (isLtr) pillPositionX * tabWidth + effectivePanelOffset
                            else size.width - (pillPositionX + 1f) * tabWidth + effectivePanelOffset
                    }
                    .then(
                        if (activeBackdrop != null) {
                            Modifier.drawBackdrop(
                                backdrop = activeBackdrop,
                                shape = { capsuleShape },
                                effects = {
                                    val progress = if (animationsEnabled) dampedDragAnimation.pressProgress else 0f
                                    vibrancy()
                                    if (progress < 0.999f) blur(8f.dp.toPx() * (1f - progress))
                                    lens(
                                        10f.dp.toPx() * progress,
                                        14f.dp.toPx() * progress,
                                        chromaticAberration = true,
                                    )
                                },
                                highlight = {
                                    val progress = if (animationsEnabled) dampedDragAnimation.pressProgress else 0f
                                    Highlight.Default.copy(alpha = progress)
                                },
                                shadow = {
                                    val progress = if (animationsEnabled) dampedDragAnimation.pressProgress else 0f
                                    Shadow(alpha = progress)
                                },
                                innerShadow = {
                                    val progress = if (animationsEnabled) dampedDragAnimation.pressProgress else 0f
                                    InnerShadow(
                                        radius = 8f.dp * progress,
                                        alpha = progress,
                                    )
                                },
                                layerBlock = {
                                    if (animationsEnabled) {
                                        scaleX = dampedDragAnimation.scaleX
                                        scaleY = dampedDragAnimation.scaleY
                                        val velocity = dampedDragAnimation.velocity / 10f
                                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                    }
                                },
                                onDrawSurface = {
                                    val progress = if (animationsEnabled) dampedDragAnimation.pressProgress else 0f
                                    drawRect(
                                        palette.glassNavCapsuleFill,
                                        alpha = 1f - progress,
                                    )
                                    drawRect(palette.popupBackdropScrim.copy(alpha = 0.08f * progress))
                                },
                            )
                        } else if (translucencyEnabled) {
                            Modifier
                                .graphicsLayer {
                                    if (animationsEnabled) {
                                        scaleX = dampedDragAnimation.scaleX
                                        scaleY = dampedDragAnimation.scaleY
                                        val velocity = dampedDragAnimation.velocity / 10f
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
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides {
                    if (animationsEnabled) {
                        lerp(1f, 1.15f, dampedDragAnimation.pressProgress)
                    } else {
                        1f
                    }
                },
            ) {
                Row(
                    Modifier
                        .graphicsLayer {
                            translationX = effectivePanelOffset
                        }
                        .then(interactiveHighlight.gestureModifier)
                        .then(dampedDragAnimation.modifier)
                        .height(YtxNavHeight)
                        .fillMaxWidth()
                        .padding(4f.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NavTabSpecs.forEach { spec ->
                        val isSelected = spec.tab == activeTab
                        LiquidNavSlot(
                            spec = spec,
                            isSelected = isSelected,
                            hideLabels = hideLabels,
                            onClick = {
                                view.navHaptic(12L, 130)
                                latestOnSelectTab(spec.tab)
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
    isSelected: Boolean,
    hideLabels: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val scale = LocalLiquidBottomTabScale.current
    val contentColor = if (isSelected) {
        palette.accent
    } else if (palette.disableTranslucency) {
        palette.textSecondary
    } else {
        palette.glassNavInactiveContent
    }
    val capsuleShape = Capsule()
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .clip(capsuleShape)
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
