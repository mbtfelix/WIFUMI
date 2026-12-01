package com.zykrave.wifumi.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext

object CreamInkMotion {
    fun <T> calmSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> needleSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 180f
    )

    fun <T> navMorphSpring() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> navBarVisibilitySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun isSystemReducedMotion(context: Context): Boolean {
        return try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun rememberEffectiveReducedMotion(userReducedMotion: Boolean): Boolean {
    val context = LocalContext.current
    val systemReduced = remember(context) { CreamInkMotion.isSystemReducedMotion(context) }
    return userReducedMotion || systemReduced
}

fun HapticFeedback.performLightTick(enabled: Boolean) {
    if (enabled) {
        performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}

fun HapticFeedback.performConfirmTick(enabled: Boolean) {
    if (enabled) {
        performHapticFeedback(HapticFeedbackType.LongPress)
    }
}
