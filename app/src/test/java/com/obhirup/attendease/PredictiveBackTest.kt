package com.obhirup.attendease

import androidx.activity.BackEventCompat
import androidx.compose.animation.core.FastOutSlowInEasing
import com.obhirup.attendease.ui.components.PredictiveBackMath
import com.obhirup.attendease.ui.theme.AppMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictiveBackTest {

    @Test
    fun `clampProgress bounds invalid and out-of-range inputs cleanly`() {
        assertEquals(0f, PredictiveBackMath.clampProgress(-0.5f), 1e-6f)
        assertEquals(0f, PredictiveBackMath.clampProgress(0f), 1e-6f)
        assertEquals(0.42f, PredictiveBackMath.clampProgress(0.42f), 1e-6f)
        assertEquals(1f, PredictiveBackMath.clampProgress(1f), 1e-6f)
        assertEquals(1f, PredictiveBackMath.clampProgress(1.8f), 1e-6f)
        assertEquals(0f, PredictiveBackMath.clampProgress(Float.NaN), 1e-6f)
        assertEquals(0f, PredictiveBackMath.clampProgress(Float.POSITIVE_INFINITY), 1e-6f)
        assertEquals(0f, PredictiveBackMath.clampProgress(Float.NEGATIVE_INFINITY), 1e-6f)
    }

    @Test
    fun `outgoing overlay slides continuously and fades monotonically from 1f to 0f with no dead zone`() {
        val width = 1000f
        val expectedMaxSlide = width * AppMotion.SHARED_AXIS_OFFSET_FACTOR // 100f

        assertEquals(
            0f,
            PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(0f, width, forward = false, disableAnimations = false),
            1e-5f,
        )
        assertEquals(1f, PredictiveBackMath.resolveSharedAxisOutgoingAlpha(0f, disableAnimations = false), 1e-5f)

        val progressSamples = listOf(0f, 0.15f, 0.35f, 0.50f, 0.75f, 0.90f, 1.0f)
        val alphas = progressSamples.map { PredictiveBackMath.resolveSharedAxisOutgoingAlpha(it, disableAnimations = false) }
        for (i in 0 until alphas.lastIndex) {
            assertTrue(
                "Outgoing alpha must decrease strictly across all samples without premature dead zone",
                alphas[i] > alphas[i + 1],
            )
        }
        assertTrue(
            "At 0.35f outgoing overlay must remain non-zero so it crossfades continuously onto alpha=1f parent",
            PredictiveBackMath.resolveSharedAxisOutgoingAlpha(0.35f, disableAnimations = false) > 0.25f,
        )
        assertEquals(0f, PredictiveBackMath.resolveSharedAxisOutgoingAlpha(1f, disableAnimations = false), 1e-5f)

        val midProgress = 0.45f
        val expectedSlide = expectedMaxSlide * FastOutSlowInEasing.transform(midProgress)
        listOf(
            BackEventCompat.EDGE_LEFT,
            BackEventCompat.EDGE_RIGHT,
            BackEventCompat.EDGE_NONE,
        ).forEach { edge ->
            assertEquals(
                expectedSlide,
                PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(
                    progress = midProgress,
                    widthPx = width,
                    forward = false,
                    disableAnimations = false,
                    swipeEdge = edge,
                ),
                1e-4f,
            )
        }

        assertEquals(
            -expectedMaxSlide,
            PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(1f, width, forward = true, disableAnimations = false),
            1e-4f,
        )
        assertEquals(
            expectedMaxSlide,
            PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(1f, width, forward = false, disableAnimations = false),
            1e-4f,
        )
    }

    @Test
    fun `underlying parent stays strictly at alpha 1f while sliding parallax and incoming overlay fades 0f to 1f continuously`() {
        val width = 1000f
        val expectedMaxSlide = width * AppMotion.SHARED_AXIS_OFFSET_FACTOR // 100f

        assertEquals(
            -expectedMaxSlide,
            PredictiveBackMath.resolveSharedAxisIncomingTranslationX(0f, width, forward = false, disableAnimations = false),
            1e-4f,
        )
        assertEquals(0f, PredictiveBackMath.resolveSharedAxisIncomingAlpha(0f, disableAnimations = false), 1e-5f)

        val progressSamples = listOf(0f, 0.15f, 0.35f, 0.55f, 0.80f, 1.0f)
        val incomingAlphas = progressSamples.map { PredictiveBackMath.resolveSharedAxisIncomingAlpha(it, disableAnimations = false) }
        for (i in 0 until incomingAlphas.lastIndex) {
            assertTrue(
                "Incoming top overlay alpha must increase strictly from 0f to 1f with no delay gap",
                incomingAlphas[i] < incomingAlphas[i + 1],
            )
        }
        progressSamples.forEach { p ->
            assertEquals(
                1f,
                PredictiveBackMath.resolveSharedAxisParentAlpha(progress = p, disableAnimations = false),
                1e-6f,
            )
        }

        val midShift = -expectedMaxSlide * (1f - FastOutSlowInEasing.transform(0.5f))
        assertEquals(
            midShift,
            PredictiveBackMath.resolveSharedAxisIncomingTranslationX(0.5f, width, forward = false, disableAnimations = false),
            1e-4f,
        )
        assertEquals(
            0f,
            PredictiveBackMath.resolveSharedAxisIncomingTranslationX(1f, width, forward = false, disableAnimations = false),
            1e-5f,
        )
        assertEquals(1f, PredictiveBackMath.resolveSharedAxisIncomingAlpha(1f, disableAnimations = false), 1e-5f)

        assertEquals(
            expectedMaxSlide,
            PredictiveBackMath.resolveSharedAxisIncomingTranslationX(0f, width, forward = true, disableAnimations = false),
            1e-4f,
        )
    }

    @Test
    fun `continuous commit completion preserves release pose and scales remaining duration cleanly`() {
        val width = 1080f
        assertEquals(300, PredictiveBackMath.resolveRemainingDurationMillis(0f, disableAnimations = false))
        assertEquals(225, PredictiveBackMath.resolveRemainingDurationMillis(0.25f, disableAnimations = false))
        assertEquals(150, PredictiveBackMath.resolveRemainingDurationMillis(0.50f, disableAnimations = false))
        assertEquals(0, PredictiveBackMath.resolveRemainingDurationMillis(1f, disableAnimations = false))

        assertEquals(0, PredictiveBackMath.resolveCancelDurationMillis(0f, disableAnimations = false))
        assertEquals(120, PredictiveBackMath.resolveCancelDurationMillis(0.10f, disableAnimations = false))
        assertEquals(180, PredictiveBackMath.resolveCancelDurationMillis(0.60f, disableAnimations = false))
        assertEquals(300, PredictiveBackMath.resolveCancelDurationMillis(1f, disableAnimations = false))

        listOf(0.18f, 0.35f, 0.72f, 1.0f).forEach { releaseProgress ->
            val scrubOutX = PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(releaseProgress, width, forward = false, false)
            val scrubOutAlpha = PredictiveBackMath.resolveSharedAxisOutgoingAlpha(releaseProgress, false)
            val scrubInX = PredictiveBackMath.resolveSharedAxisIncomingTranslationX(releaseProgress, width, forward = false, false)
            val parentAlpha = PredictiveBackMath.resolveSharedAxisParentAlpha(releaseProgress, false)

            assertEquals(scrubOutX, PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(releaseProgress, width, false, false), 1e-6f)
            assertEquals(scrubOutAlpha, PredictiveBackMath.resolveSharedAxisOutgoingAlpha(releaseProgress, false), 1e-6f)
            assertEquals(scrubInX, PredictiveBackMath.resolveSharedAxisIncomingTranslationX(releaseProgress, width, false, false), 1e-6f)
            assertEquals(1f, parentAlpha, 1e-6f)
        }
    }

    @Test
    fun `compact dialog and selection helpers work and focus mode bypasses everything to identity`() {
        assertEquals(1f, PredictiveBackMath.resolveScale(0f, false), 1e-6f)
        assertEquals(AppMotion.PREDICTIVE_BACK_COMPACT_MIN_SCALE, PredictiveBackMath.resolveScale(1f, false), 1e-5f)
        assertEquals(1f, PredictiveBackMath.resolveAlpha(0f, false), 1e-6f)
        assertEquals(AppMotion.PREDICTIVE_BACK_SELECTION_MIN_ALPHA, PredictiveBackMath.resolveAlpha(1f, false), 1e-5f)
        assertEquals(24f, PredictiveBackMath.resolveTranslationX(1f, BackEventCompat.EDGE_LEFT, 24f, false), 1e-5f)
        assertEquals(-24f, PredictiveBackMath.resolveTranslationX(1f, BackEventCompat.EDGE_RIGHT, 24f, false), 1e-5f)

        listOf(0f, 0.3f, 0.8f, 1f).forEach { progress ->
            assertEquals(0f, PredictiveBackMath.resolveSharedAxisSlideFraction(progress, disableAnimations = true), 1e-6f)
            assertEquals(0f, PredictiveBackMath.resolveSharedAxisOutgoingTranslationX(progress, 1000f, false, disableAnimations = true), 1e-6f)
            assertEquals(0f, PredictiveBackMath.resolveSharedAxisIncomingTranslationX(progress, 1000f, false, disableAnimations = true), 1e-6f)
            assertEquals(1f, PredictiveBackMath.resolveSharedAxisOutgoingAlpha(progress, disableAnimations = true), 1e-6f)
            assertEquals(1f, PredictiveBackMath.resolveSharedAxisIncomingAlpha(progress, disableAnimations = true), 1e-6f)
            assertEquals(1f, PredictiveBackMath.resolveSharedAxisParentAlpha(progress, disableAnimations = true), 1e-6f)
            assertEquals(1f, PredictiveBackMath.resolveScale(progress, disableAnimations = true), 1e-6f)
            assertEquals(0f, PredictiveBackMath.resolveTranslationX(progress, BackEventCompat.EDGE_LEFT, 24f, disableAnimations = true), 1e-6f)
            assertEquals(1f, PredictiveBackMath.resolveAlpha(progress, disableAnimations = true), 1e-6f)
        }
        assertEquals(0, PredictiveBackMath.resolveRemainingDurationMillis(0.4f, disableAnimations = true))
        assertEquals(0, PredictiveBackMath.resolveCancelDurationMillis(0.4f, disableAnimations = true))
        assertTrue(AppMotion.SHARED_AXIS_X_DURATION_MS == 300)
    }
}
