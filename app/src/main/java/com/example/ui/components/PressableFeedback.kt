package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audio.GameHapticManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Global native Android haptic feedback provider available to every screen, dialog, and control.
 */
val LocalGameHaptics = staticCompositionLocalOf<GameHapticManager?> { null }

/**
 * Global non-scaling button press feedback constants:
 * - Strictly zero scaling (never shrinks parent containers, layouts, or surrounding elements)
 * - Subtle 1.5dp (~1–2px on mdpi/hdpi, ~2–4px on xhdpi/xxhdpi) downward physical press shift
 * - Subtle GPU alpha/brightness response on the interactive button's own pixels only
 * - Shadow reduction factor (1.0 -> 0.42) for tactile depressed-elevation depth
 * - Smooth 115ms transition on press and release with zero layout dimension changes
 */
object GlobalButtonPressDefaults {
    const val DURATION_MS = 115
    const val MIN_QUICK_TAP_HOLD_MS = 60L
    const val PRESSED_ALPHA_DELTA = 0.12f
    const val PRESSED_SHADOW_FACTOR = 0.42f
    val PRESS_DEPTH: Dp = 1.5.dp
}

data class ButtonPressVisualState(
    val isPressed: Boolean,
    val progress: Float,
    val depthPx: Float,
    val brightnessAlpha: Float,
    val shadowFactor: Float
) {
    val isAnimating: Boolean
        get() = progress > 0.005f
}

/**
 * Tracks touch-down, touch-up, and touch-cancel interactions for any interactive Compose button,
 * icon, card, or toggle without altering layout dimensions or scaling surrounding UI:
 * - Press & hold: smoothly shifts downward by [pressDepth], adjusts brightness and shadow depth.
 * - Quick tap: preserves a crisp visual response without ever delaying or blocking `onClick`.
 * - Cancel / drag-away / disabled: immediately releases so buttons never get stuck pressed.
 * - Rapid repeated taps: cancels any trailing hold cleanly on the next touch-down.
 */
@Composable
fun rememberGlobalButtonPressState(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressDepth: Dp = GlobalButtonPressDefaults.PRESS_DEPTH,
    durationMs: Int = GlobalButtonPressDefaults.DURATION_MS
): ButtonPressVisualState {
    val isPressed by interactionSource.collectIsPressedAsState()
    var pulseActive by remember(interactionSource) { mutableStateOf(false) }
    var pressDownMs by remember(interactionSource) { mutableLongStateOf(0L) }

    LaunchedEffect(interactionSource, enabled) {
        if (!enabled) {
            pulseActive = false
            return@LaunchedEffect
        }
        interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressDownMs = SystemClock.elapsedRealtime()
                    pulseActive = true
                }
                is PressInteraction.Release -> {
                    val heldMs = SystemClock.elapsedRealtime() - pressDownMs
                    val remainingHold = (GlobalButtonPressDefaults.MIN_QUICK_TAP_HOLD_MS - heldMs)
                        .coerceAtLeast(0L)
                    if (remainingHold > 0L) {
                        delay(remainingHold)
                    }
                    pulseActive = false
                }
                is PressInteraction.Cancel -> {
                    pulseActive = false
                }
            }
        }
    }

    val effectivePressed = enabled && (isPressed || pulseActive)
    val targetDepthPx = with(LocalDensity.current) { pressDepth.toPx() }

    val progress by animateFloatAsState(
        targetValue = if (effectivePressed) 1f else 0f,
        animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        label = "global_btn_press_progress"
    )

    return ButtonPressVisualState(
        isPressed = effectivePressed,
        progress = progress,
        depthPx = targetDepthPx * progress,
        brightnessAlpha = 1f - (GlobalButtonPressDefaults.PRESSED_ALPHA_DELTA * progress),
        shadowFactor = 1f - ((1f - GlobalButtonPressDefaults.PRESSED_SHADOW_FACTOR) * progress)
    )
}

/**
 * Reusable global press feedback modifier strictly for individual interactive Compose buttons,
 * toggles, and icons. Applies GPU-only downward movement (1.5dp) and subtle brightness shift
 * with ZERO scaling, ZERO layout size change, and ZERO impact on surrounding screen elements.
 */
@Composable
fun Modifier.globalButtonPressAnimation(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressDepth: Dp = GlobalButtonPressDefaults.PRESS_DEPTH,
    durationMs: Int = GlobalButtonPressDefaults.DURATION_MS
): Modifier {
    val pressState = rememberGlobalButtonPressState(
        interactionSource = interactionSource,
        enabled = enabled,
        pressDepth = pressDepth,
        durationMs = durationMs
    )
    return this.applyButtonPressTransform(pressState)
}

/**
 * Applies a precomputed non-scaling [ButtonPressVisualState] transform via GPU `graphicsLayer`
 * (downward micro-translation + subtle brightness shift only; never scales or shifts layout).
 */
fun Modifier.applyButtonPressTransform(pressState: ButtonPressVisualState): Modifier =
    this.graphicsLayer {
        translationY = pressState.depthPx
        alpha = pressState.brightnessAlpha
    }
