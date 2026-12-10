package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.core.content.ContextCompat

/**
 * Structured result returned by native Android vibration calls (including the Settings Test button)
 * so the UI never reports a fake success when hardware, permissions, or settings block vibration.
 */
data class VibrationResult(
    val executed: Boolean,
    val diagnosticCode: String,
    val message: String
)

/**
 * Native Android vibration & haptic feedback controller backed by [VibratorManager] / [Vibrator],
 * [VibrationEffect.createOneShot], and [HapticFeedbackConstants].
 *
 * - Resolves hardware vibrator via [VibratorManager] (API 31+, inspecting `defaultVibrator` and
 *   `vibratorIds`) with legacy [Context.VIBRATOR_SERVICE] fallback.
 * - Uses [VibrationAttributes.USAGE_TOUCH] when Android Touch Feedback is enabled (works even in
 *   Silent mode) and direct 1-argument `Vibrator.vibrate(VibrationEffect)` when system Touch
 *   Feedback is disabled, avoiding `USAGE_MEDIA` which is silently dropped on many Android 13–15 OEMs.
 * - Uses unmistakable ERM/LRA-friendly pulse durations (38ms light, 58ms action, 100ms test).
 * - Controlled globally by the user's persistent in-app Vibration ON/OFF setting (default ON).
 * - Deduplicates rapid/overlapping triggers via a monotonic cooldown gate.
 * - Logs real diagnostic causes via [Log] and returns accurate [VibrationResult] status.
 */
class GameHapticManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var vibrationEnabled: Boolean = prefs.getBoolean(KEY_VIBRATION_ENABLED, DEFAULT_VIBRATION_ENABLED)

    private val vibrator: Vibrator? by lazy { resolveVibrator() }

    @Volatile
    private var lastVibrateElapsedMs: Long = 0L

    private fun resolveVibrator(): Vibrator? {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                if (manager != null) {
                    val def = manager.defaultVibrator
                    if (def.hasVibrator()) return def
                    for (id in manager.vibratorIds) {
                        val candidate = manager.getVibrator(id)
                        if (candidate.hasVibrator()) return candidate
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "VibratorManager lookup failed; falling back to VIBRATOR_SERVICE", e)
        }
        return try {
            @Suppress("DEPRECATION")
            val legacy = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (legacy != null && legacy.hasVibrator()) legacy else null
        } catch (e: Exception) {
            Log.e(TAG, "Legacy VIBRATOR_SERVICE lookup failed", e)
            null
        }
    }

    fun isEnabled(): Boolean = vibrationEnabled

    fun hasHardwareVibrator(): Boolean {
        val vib = vibrator
        return vib != null && try {
            vib.hasVibrator()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Immediately enables or disables vibration across the entire app and persists the preference
     * synchronously so subsequent launches restore the exact selection from Frame 1.
     */
    fun setEnabled(enabled: Boolean) {
        vibrationEnabled = enabled
        prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply()
        if (!enabled) {
            try {
                vibrator?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to cancel active vibration on disable", e)
            }
        }
    }

    /**
     * Short, light physical vibration for normal button taps, navigation icons, settings toggles,
     * shop selections, and vehicle taps.
     */
    fun performLightTap(view: View? = null): VibrationResult = triggerPulse(
        durationMs = LIGHT_DURATION_MS,
        amplitude = LIGHT_AMPLITUDE,
        fallbackConstant = HapticFeedbackConstants.KEYBOARD_TAP,
        view = view,
        bypassCooldown = false
    )

    /**
     * Slightly crisper short pulse for important game actions: Play, Undo, Clear, Sort,
     * unlocking a parking slot, purchasing items, claiming rewards, and vehicle collisions.
     */
    fun performActionClick(view: View? = null): VibrationResult = triggerPulse(
        durationMs = ACTION_DURATION_MS,
        amplitude = ACTION_AMPLITUDE,
        fallbackConstant = HapticFeedbackConstants.VIRTUAL_KEY,
        view = view,
        bypassCooldown = false
    )

    /**
     * Explicit diagnostic test trigger wired to Settings -> Test Vibration.
     * Bypasses tap cooldown, validates permission & hardware motor availability, triggers a clear
     * 100ms native Android vibration pulse, and returns an honest execution result.
     */
    fun testVibration(view: View? = null): VibrationResult = triggerPulse(
        durationMs = TEST_DURATION_MS,
        amplitude = TEST_AMPLITUDE,
        fallbackConstant = HapticFeedbackConstants.LONG_PRESS,
        view = view,
        bypassCooldown = true
    )

    private fun isSystemTouchFeedbackEnabled(): Boolean = try {
        Settings.System.getInt(
            appContext.contentResolver,
            Settings.System.HAPTIC_FEEDBACK_ENABLED,
            1
        ) != 0
    } catch (_: Exception) {
        true
    }

    private fun getRingerMode(): Int = try {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    } catch (_: Exception) {
        AudioManager.RINGER_MODE_NORMAL
    }

    private fun triggerPulse(
        durationMs: Long,
        amplitude: Int,
        fallbackConstant: Int,
        view: View?,
        bypassCooldown: Boolean
    ): VibrationResult {
        if (!vibrationEnabled) {
            Log.d(TAG, "Skipped vibration: in-app vibration setting is OFF")
            return VibrationResult(
                executed = false,
                diagnosticCode = "DISABLED_IN_APP",
                message = "Vibration is OFF. Turn Vibration ON first."
            )
        }

        if (!bypassCooldown) {
            val now = SystemClock.elapsedRealtime()
            synchronized(this) {
                if (now - lastVibrateElapsedMs < MIN_PULSE_INTERVAL_MS) {
                    return VibrationResult(
                        executed = false,
                        diagnosticCode = "COOLDOWN",
                        message = "Skipped duplicate pulse within cooldown."
                    )
                }
                lastVibrateElapsedMs = now
            }
        } else {
            synchronized(this) {
                lastVibrateElapsedMs = SystemClock.elapsedRealtime()
            }
        }

        val hasPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.VIBRATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            Log.e(TAG, "Vibration failed: android.permission.VIBRATE is NOT granted")
            return VibrationResult(
                executed = false,
                diagnosticCode = "MISSING_PERMISSION",
                message = "Missing Android VIBRATE permission."
            )
        }

        val vib = vibrator
        if (vib == null || !hasHardwareVibrator()) {
            Log.w(TAG, "Hardware vibrator unavailable on this device (vibrator=$vib)")
            val viewHapticOk = tryViewHapticFallback(view, fallbackConstant)
            return if (viewHapticOk) {
                VibrationResult(
                    executed = true,
                    diagnosticCode = "VIEW_HAPTIC_FALLBACK",
                    message = "Triggered Android view haptic feedback."
                )
            } else {
                VibrationResult(
                    executed = false,
                    diagnosticCode = "NO_HARDWARE",
                    message = "No vibration motor detected on this device."
                )
            }
        }

        val touchFeedbackEnabled = isSystemTouchFeedbackEnabled()
        val ringerMode = getRingerMode()

        return try {
            val safeAmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vib.hasAmplitudeControl()) {
                amplitude.coerceIn(1, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }

            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    val effect = VibrationEffect.createOneShot(durationMs, safeAmp)
                    if (touchFeedbackEnabled) {
                        val attrs = VibrationAttributes.Builder()
                            .setUsage(VibrationAttributes.USAGE_TOUCH)
                            .build()
                        vib.vibrate(effect, attrs)
                    } else {
                        // System touch haptics disabled: route through default vibrator channel instead of silently dropping
                        vib.vibrate(effect)
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    val effect = VibrationEffect.createOneShot(durationMs, safeAmp)
                    vib.vibrate(effect)
                }
                else -> {
                    @Suppress("DEPRECATION")
                    vib.vibrate(durationMs)
                }
            }

            Log.d(
                TAG,
                "Executed native vibration: duration=${durationMs}ms, amp=$safeAmp, api=${Build.VERSION.SDK_INT}, touchHaptics=$touchFeedbackEnabled, ringerMode=$ringerMode"
            )

            val note = if (ringerMode == AudioManager.RINGER_MODE_SILENT && !touchFeedbackEnabled) {
                "Vibration sent (${durationMs}ms) — device is in Silent mode with Touch Haptics off."
            } else {
                "Vibration triggered (${durationMs}ms native pulse)."
            }
            VibrationResult(
                executed = true,
                diagnosticCode = "OK",
                message = note
            )
        } catch (se: SecurityException) {
            Log.e(TAG, "SecurityException executing native vibration", se)
            val fallbackOk = tryViewHapticFallback(view, fallbackConstant)
            if (fallbackOk) {
                VibrationResult(
                    executed = true,
                    diagnosticCode = "VIEW_HAPTIC_FALLBACK",
                    message = "Triggered system haptic fallback."
                )
            } else {
                VibrationResult(
                    executed = false,
                    diagnosticCode = "SECURITY_EXCEPTION",
                    message = "Vibration blocked by Android permission policy."
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error executing native vibration", e)
            val fallbackOk = tryViewHapticFallback(view, fallbackConstant)
            if (fallbackOk) {
                VibrationResult(
                    executed = true,
                    diagnosticCode = "VIEW_HAPTIC_FALLBACK",
                    message = "Triggered system haptic fallback."
                )
            } else {
                VibrationResult(
                    executed = false,
                    diagnosticCode = "ERROR",
                    message = "Vibration error: ${e.localizedMessage ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    private fun tryViewHapticFallback(view: View?, constant: Int): Boolean {
        if (view == null) return false
        return try {
            view.performHapticFeedback(
                constant,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
        } catch (e: Exception) {
            Log.w(TAG, "View haptic fallback failed", e)
            false
        }
    }

    companion object {
        private const val TAG = "ParkGridHaptics"

        const val PREFS_NAME = "parkgrid_haptic_prefs"
        const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        const val DEFAULT_VIBRATION_ENABLED = true

        const val MIN_PULSE_INTERVAL_MS = 55L
        const val LIGHT_DURATION_MS = 38L
        const val LIGHT_AMPLITUDE = 215
        const val ACTION_DURATION_MS = 58L
        const val ACTION_AMPLITUDE = 255
        const val TEST_DURATION_MS = 100L
        const val TEST_AMPLITUDE = 255
    }
}
