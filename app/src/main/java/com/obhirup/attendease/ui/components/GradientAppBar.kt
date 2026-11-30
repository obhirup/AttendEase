package com.obhirup.attendease.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.obhirup.attendease.ui.theme.AppPalette
import com.obhirup.attendease.ui.theme.LocalAppPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

val GradientAppBarCollapsedHeight = 58.dp
val GradientAppBarExpandedHeight = 180.dp
val GradientAppBarCompactExpandedHeight = 136.dp
val GradientAppBarCollapseDelta: Dp = GradientAppBarExpandedHeight - GradientAppBarCollapsedHeight
val GradientAppBarToolbarHeight = 74.dp

/**
 * Computes Cashew-proportioned tall expanded header height from viewport height (`dp` below status bar).
 * Tall portrait viewports open spaciously (`~176–184.dp`), compact/shorter screens scale cleanly (`~132.dp`),
 * and tabbed pushed screens (`compact = true`) use `~112–140.dp` so embedded tabs stay balanced.
 */
fun resolveCashewExpandedHeight(
    screenHeightDp: Int,
    compact: Boolean = false,
): Dp {
    val t = ((screenHeightDp - 640f) / (860f - 640f)).coerceIn(0f, 1f)
    return if (compact) {
        lerp(112.dp, 140.dp, t)
    } else {
        lerp(132.dp, 184.dp, t)
    }
}

/**
 * Pure scroll-linked state controlling Cashew-inspired collapsing header expansion/collapse (`0f..1f`).
 */
@Stable
class CollapsingHeaderState(
    val maxCollapseOffsetPx: Float,
    initialCollapsed: Boolean = false,
) {
    var scrollOffsetPx: Float by mutableFloatStateOf(
        if (initialCollapsed) maxCollapseOffsetPx.coerceAtLeast(0f) else 0f,
    )
        private set

    val collapseFraction: Float
        get() = if (maxCollapseOffsetPx <= 0f) {
            1f
        } else {
            (scrollOffsetPx / maxCollapseOffsetPx).coerceIn(0f, 1f)
        }

    fun consumePreScrollDelta(dy: Float, canScrollVertically: Boolean): Float {
        if (maxCollapseOffsetPx <= 0f || dy >= 0f) return 0f
        if (!canScrollVertically && scrollOffsetPx <= 0f) return 0f

        val previous = scrollOffsetPx
        val target = (previous - dy).coerceIn(0f, maxCollapseOffsetPx)
        scrollOffsetPx = target
        return previous - target // negative when header absorbed upward drag
    }

    fun consumePostScrollAvailable(availableDy: Float): Float {
        if (maxCollapseOffsetPx <= 0f || availableDy <= 0f || scrollOffsetPx <= 0f) return 0f

        val previous = scrollOffsetPx
        val target = (previous - availableDy).coerceIn(0f, maxCollapseOffsetPx)
        scrollOffsetPx = target
        return previous - target // positive when header expanded on downward pull
    }

    fun reset() {
        scrollOffsetPx = 0f
    }

    suspend fun settleIfNeeded(focusMode: Boolean) {
        if (maxCollapseOffsetPx <= 0f) return
        val f = collapseFraction
        if (f <= 0f || f >= 1f) return
        val target = if (f >= 0.45f) maxCollapseOffsetPx else 0f
        if (focusMode) {
            scrollOffsetPx = target
        } else {
            val anim = Animatable(scrollOffsetPx)
            anim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            ) {
                scrollOffsetPx = value
            }
        }
    }
}

@Stable
class CollapsingHeaderBehavior(
    val state: CollapsingHeaderState,
    private val canScrollVertically: () -> Boolean,
    private val focusModeProvider: () -> Boolean,
    private val scope: CoroutineScope,
) {
    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y < 0f && abs(available.y) >= abs(available.x) * 0.5f) {
                val consumedY = state.consumePreScrollDelta(
                    dy = available.y,
                    canScrollVertically = canScrollVertically(),
                )
                if (consumedY != 0f) {
                    return Offset(0f, consumedY)
                }
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (available.y > 0f && abs(available.y) >= abs(available.x) * 0.5f) {
                val consumedY = state.consumePostScrollAvailable(available.y)
                if (consumedY != 0f) {
                    return Offset(0f, consumedY)
                }
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            scope.launch {
                state.settleIfNeeded(focusModeProvider())
            }
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberCollapsingHeaderBehavior(
    canScrollVertically: () -> Boolean,
    collapseRange: Dp? = null,
    compact: Boolean = false,
): CollapsingHeaderBehavior {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val scope = rememberCoroutineScope()
    val effectiveCollapseRange = collapseRange
        ?: (resolveCashewExpandedHeight(screenHeightDp, compact = compact) - GradientAppBarCollapsedHeight)
    val maxCollapsePx = with(density) { effectiveCollapseRange.toPx().coerceAtLeast(1f) }
    val state = remember(maxCollapsePx) { CollapsingHeaderState(maxCollapseOffsetPx = maxCollapsePx) }
    return remember(state, scope) {
        CollapsingHeaderBehavior(
            state = state,
            canScrollVertically = canScrollVertically,
            focusModeProvider = { palette.disableAnimations },
            scope = scope,
        )
    }
}

/**
 * Computes the top tonal gradient color matching Flutter `GradientAppBar.topGradientColor`.
 * Returns solid `palette.background` when translucency is disabled, and noticeable soft fade
 * across Light, Dark, AMOLED, and Monochrome palettes otherwise.
 */
fun gradientAppBarTopColor(palette: AppPalette): Color {
    if (palette.disableTranslucency) {
        return palette.background
    }
    val tintAlpha = when {
        palette.monochromeMode && palette.amoledMode -> 0.14f
        palette.monochromeMode && palette.isDark -> 0.18f
        palette.monochromeMode -> 0.14f
        palette.amoledMode -> 0.28f
        palette.isDark -> 0.34f
        else -> 0.24f
    }
    return palette.accent.copy(alpha = tintAlpha).compositeOver(palette.background)
}

fun gradientAppBarCollapsedSurfaceColor(palette: AppPalette): Color {
    if (palette.disableTranslucency) {
        return palette.background
    }
    val tintAlpha = when {
        palette.monochromeMode && palette.amoledMode -> 0.09f
        palette.monochromeMode && palette.isDark -> 0.11f
        palette.monochromeMode -> 0.08f
        palette.amoledMode -> 0.16f
        palette.isDark -> 0.20f
        else -> 0.15f
    }
    return palette.accent.copy(alpha = tintAlpha).compositeOver(palette.background)
}

@Composable
fun GradientAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    showBottomDivider: Boolean = false,
    collapseState: CollapsingHeaderState? = null,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    val fraction = collapseState?.collapseFraction ?: 1f
    val isCollapsible = collapseState != null

    val titleSizeSp = if (isCollapsible) {
        lerp(32f, 20f, fraction)
    } else {
        22f
    }
    val letterSpacingSp = if (isCollapsible) {
        lerp(-0.5f, 0f, fraction)
    } else {
        0f
    }

    GradientAppBar(
        titleContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = titleSizeSp.sp,
                    lineHeight = (titleSizeSp + 4f).sp,
                    letterSpacing = letterSpacingSp.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
                maxLines = if (isCollapsible && fraction < 0.35f) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        onNavigateBack = onNavigateBack,
        navigationIcon = navigationIcon,
        actions = actions,
        showBottomDivider = showBottomDivider,
        collapseState = collapseState,
        bottomContent = bottomContent,
    )
}

@Composable
fun GradientAppBar(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    showBottomDivider: Boolean = false,
    collapseState: CollapsingHeaderState? = null,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val hasLeading = navigationIcon != null || onNavigateBack != null
    val isCollapsible = collapseState != null
    val fraction = collapseState?.collapseFraction ?: 1f

    val expandedHeight = if (collapseState != null) {
        GradientAppBarCollapsedHeight + with(density) { collapseState.maxCollapseOffsetPx.toDp() }
    } else {
        resolveCashewExpandedHeight(screenHeightDp)
    }

    val topGradientColor = gradientAppBarTopColor(palette)
    val collapsedBottomColor = if (isCollapsible) {
        lerp(palette.background, gradientAppBarCollapsedSurfaceColor(palette), fraction)
    } else {
        palette.background
    }

    val barHeight = if (isCollapsible) {
        lerp(expandedHeight, GradientAppBarCollapsedHeight, fraction)
    } else {
        GradientAppBarToolbarHeight
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    0.0f to topGradientColor,
                    0.38f to lerp(topGradientColor, collapsedBottomColor, 0.25f),
                    1.0f to collapsedBottomColor,
                ),
            ),
    ) {
        Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))

        if (isCollapsible) {
            var actionsWidthPx by remember { mutableIntStateOf(0) }
            val actionsWidthDp = with(density) { actionsWidthPx.toDp() }
            val actionsReserveDp = if (actionsWidthDp > 0.dp) actionsWidthDp + 10.dp else 16.dp

            val titleStartPad = if (hasLeading) lerp(18.dp, 54.dp, fraction) else 18.dp
            val titleEndPad = lerp(18.dp, actionsReserveDp, fraction)
            val expandedTitleTop = (expandedHeight - 94.dp).coerceAtLeast(
                if (hasLeading) 50.dp else 28.dp,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight),
            ) {
                if (hasLeading) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .height(GradientAppBarCollapsedHeight)
                            .padding(start = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (navigationIcon != null) {
                            navigationIcon()
                        } else if (onNavigateBack != null) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = palette.textPrimary,
                                )
                            }
                        }
                    }
                }

                // Trailing actions anchor cleanly in the top 58.dp pinned toolbar band
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .height(GradientAppBarCollapsedHeight)
                        .padding(end = 6.dp)
                        .onSizeChanged { actionsWidthPx = it.width },
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )

                // Hero title glides from spacious lower-expanded region smoothly up into pinned bar
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = titleStartPad,
                            end = titleEndPad,
                            top = lerp(expandedTitleTop, 0.dp, fraction),
                            bottom = lerp(14.dp, 0.dp, fraction),
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    titleContent()
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GradientAppBarToolbarHeight)
                    .padding(
                        start = if (hasLeading) 4.dp else 16.dp,
                        end = 8.dp,
                        top = 10.dp,
                        bottom = 6.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                } else if (onNavigateBack != null) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.textPrimary,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (hasLeading) 4.dp else 0.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    titleContent()
                }

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }

        if (bottomContent != null) {
            bottomContent()
        }

        val dividerAlpha = when {
            showBottomDivider -> 1f
            isCollapsible -> (fraction * 1.4f).coerceIn(0f, 1f)
            else -> 0f
        }
        if (dividerAlpha > 0.01f) {
            HorizontalDivider(
                thickness = 1.dp,
                color = palette.border.copy(alpha = palette.border.alpha * dividerAlpha),
            )
        }
    }
}
