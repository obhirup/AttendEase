package com.obhirup.attendease.ui.components

import android.annotation.SuppressLint
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.theme.LocalAppPalette
import java.util.Locale

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun AttendanceProgressRing(
    percentage: Double,
    minimumRequired: Double,
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
    strokeWidth: Dp = 10.dp,
    subtitle: String? = null,
    subtitleUnit: String? = null,
    goalRequired: Double? = null,
) {
    val palette = LocalAppPalette.current
    val isBelowPar = percentage < minimumRequired
    val isAboveGoal = goalRequired != null && percentage >= goalRequired
    val activeColor = when {
        palette.monochromeMode -> palette.textPrimary
        isBelowPar -> palette.absent
        isAboveGoal -> palette.present
        else -> palette.accent
    }
    val trackColor = palette.ringTrackColor

    val clampedPct = percentage.coerceIn(0.0, 100.0)
    val targetProgress = (clampedPct / 100.0).toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (palette.animationsEnabled) {
            tween(durationMillis = 550, easing = FastOutSlowInEasing)
        } else {
            snap()
        },
        label = "AttendanceRingSweep",
    )

    val pctText = String.format(Locale.US, "%.1f%%", clampedPct)
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .size(size)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        val effectiveDiameter = minOf(maxWidth, maxHeight)
        val innerDiameter = (effectiveDiameter - strokeWidth * 2f - 2.dp).coerceAtLeast(36.dp)
        // Leave generous clear air inside the circular stroke so wide labels like "100.0%" never touch the arc
        val safeTextMaxWidth = innerDiameter * 0.86f
        val safeSubtitleMaxWidth = innerDiameter * 0.80f
        val innerGap = if (effectiveDiameter < 130.dp) 1.5.dp else 4.dp

        val basePctSp = (innerDiameter.value * 0.19f / fontScale.coerceAtLeast(1f)).coerceIn(10.5f, 26f)
        val baseSubSp = (innerDiameter.value * 0.10f / fontScale.coerceAtLeast(1f)).coerceIn(8.0f, 12.5f)
        var pctFontSp by remember(pctText, safeTextMaxWidth, fontScale) {
            mutableFloatStateOf(basePctSp)
        }
        var subtitleFontSp by remember(subtitle, safeSubtitleMaxWidth, fontScale) {
            mutableFloatStateOf(baseSubSp)
        }

        Canvas(modifier = Modifier.size(effectiveDiameter)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 1.dp.toPx()
            val diameter = (this.size.minDimension - inset * 2f).coerceAtLeast(1f)
            val topLeftOffset = Offset(inset, inset)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeftOffset,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            if (animatedProgress > 0f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeftOffset,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(
            modifier = Modifier.widthIn(max = safeTextMaxWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = pctText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center,
                onTextLayout = { result ->
                    if ((result.didOverflowWidth || result.hasVisualOverflow) && pctFontSp > 9.5f) {
                        pctFontSp = (pctFontSp - 0.75f).coerceAtLeast(9.5f)
                    }
                },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = pctFontSp.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = palette.textPrimary,
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(innerGap))
                val subtitleColor = when {
                    isBelowPar && !palette.monochromeMode -> palette.absent
                    palette.isDark -> palette.textMuted
                    else -> palette.textSecondary
                }
                Text(
                    text = subtitle,
                    modifier = Modifier.widthIn(max = safeSubtitleMaxWidth),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    onTextLayout = { result ->
                        if ((result.didOverflowWidth || result.hasVisualOverflow) && subtitleFontSp > 7.5f) {
                            subtitleFontSp = (subtitleFontSp - 0.5f).coerceAtLeast(7.5f)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = subtitleFontSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = (subtitleFontSp + 1.5f).sp,
                    ),
                    color = subtitleColor,
                )
                if (!subtitleUnit.isNullOrEmpty()) {
                    Text(
                        text = subtitleUnit,
                        modifier = Modifier.widthIn(max = safeSubtitleMaxWidth),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = (subtitleFontSp * 0.92f).coerceAtLeast(7.5f).sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = (subtitleFontSp + 1f).sp,
                        ),
                        color = subtitleColor,
                    )
                }
            }
        }
    }
}
