package com.obhirup.attendease.ui.components

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.obhirup.attendease.ui.theme.AppMotion
import com.obhirup.attendease.ui.theme.LocalAppPalette

val DefaultPopupBlurRadius: Dp = 6.dp

/**
 * Reference-counted coordinator tracking active popups, dialogs, pickers, and dropdowns
 * so live hardware background blur remains active across nested overlays until all close.
 */
class PopupBlurController {
    private val activeTokens = linkedSetOf<Any>()

    var activePopupCount: Int by mutableIntStateOf(0)
        private set

    val isBlurred: Boolean
        get() = activePopupCount > 0

    fun acquire(token: Any = Any()): Any {
        if (activeTokens.add(token)) {
            activePopupCount = activeTokens.size
        }
        return token
    }

    fun release(token: Any) {
        if (activeTokens.remove(token)) {
            activePopupCount = activeTokens.size
        }
    }

    fun clear() {
        activeTokens.clear()
        activePopupCount = 0
    }
}

val LocalPopupBlurController = staticCompositionLocalOf<PopupBlurController?> { null }

/**
 * Registers an active popup/dialog/dropdown with [LocalPopupBlurController] while composed.
 */
@Composable
fun RegisterPopupBlur(enabled: Boolean = true) {
    val controller = LocalPopupBlurController.current ?: return
    DisposableEffect(controller, enabled) {
        if (!enabled) {
            onDispose {}
        } else {
            val token = controller.acquire()
            onDispose { controller.release(token) }
        }
    }
}

/**
 * Lowers Android's native heavy dialog window dim so hardware background blur shines through
 * crisply while our unified scrim handles contrast evenly across dialogs and dropdown popups.
 */
@Composable
fun TuneDialogWindowDim(dimAmount: Float = 0.16f) {
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect {
        dialogWindow?.setDimAmount(dimAmount)
    }
}

/**
 * Computes effective popup background blur radius, guaranteeing zero blur overhead when
 * [disableTranslucency] is enabled or pre-API 31 devices lack hardware RenderEffect blur.
 */
fun resolveEffectivePopupBlurRadius(
    isBlurred: Boolean,
    disableTranslucency: Boolean,
    progress: Float,
    supportsHardwareBlur: Boolean,
): Dp = if (!isBlurred || disableTranslucency || !supportsHardwareBlur) {
    0.dp
} else {
    DefaultPopupBlurRadius * progress.coerceIn(0f, 1f)
}

/**
 * Applies hardware RenderEffect blur (API 31+, 6.dp max) plus an adaptive soft scrim over [content]
 * whenever any popup/dialog/dropdown is open in [controller]. Snaps cleanly when [disableAnimations] is true,
 * and disables blur when [disableTranslucency] is true while keeping a lightweight static scrim.
 */
@Composable
fun PopupBlurContainer(
    controller: PopupBlurController,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    val blurProgress by animateFloatAsState(
        targetValue = if (controller.isBlurred) 1f else 0f,
        animationSpec = AppMotion.effectsTweenSpec(
            disableAnimations = palette.disableAnimations,
            normalMillis = AppMotion.EFFECTS_TWEEN_MS,
        ),
        label = "popupBackgroundBlur",
    )

    val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blurRadius = resolveEffectivePopupBlurRadius(
        isBlurred = controller.isBlurred,
        disableTranslucency = palette.disableTranslucency,
        progress = blurProgress,
        supportsHardwareBlur = supportsHardwareBlur,
    )
    val scrimAlpha = when {
        palette.disableTranslucency -> (palette.popupBackdropScrim.alpha * 1.45f).coerceAtMost(0.68f) * blurProgress
        supportsHardwareBlur -> palette.popupBackdropScrim.alpha * blurProgress
        else -> (palette.popupBackdropScrim.alpha * 1.45f).coerceAtMost(0.68f) * blurProgress
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (blurRadius > 0.dp) {
                        Modifier.blur(
                            radius = blurRadius,
                            edgeTreatment = BlurredEdgeTreatment.Rectangle,
                        )
                    } else {
                        Modifier
                    },
                ),
            content = content,
        )

        if (blurProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.popupBackdropScrim.copy(alpha = scrimAlpha)),
            )
        }
    }
}
