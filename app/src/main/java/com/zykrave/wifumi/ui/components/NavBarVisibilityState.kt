package com.zykrave.wifumi.ui.components

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.zykrave.wifumi.ui.theme.CreamInkSpacing

/**
 * Provides the exact animated bottom contentPadding (floating nav height + bottom margin +
 * system nav bar inset + 16dp when visible, or system nav bar inset + 16dp when hidden/absent)
 * to every scrollable screen in the app.
 */
val LocalBottomNavContentPadding = compositionLocalOf { 16.dp }

/**
 * Provides current nav bar visibility so any FAB can smoothly translate with the nav bar.
 */
val LocalNavBarVisible = compositionLocalOf { true }

/**
 * State holder hoisted to the app scaffold that controls auto-hiding of the floating bottom
 * navigation bar across all scrollable children via a single shared NestedScrollConnection.
 */
@Stable
class NavBarVisibilityState(
    private val thresholdPx: Float
) {
    var isVisible by mutableStateOf(true)
        private set

    var navBarTotalHeightDp by mutableStateOf(CreamInkSpacing.bottomNavClearance)
        private set

    var forceVisible by mutableStateOf(false)
        private set

    private var accumulatedDeltaPx: Float = 0f
    private var estimatedScrollOffsetPx: Float = 0f

    fun updateForceVisible(forced: Boolean) {
        forceVisible = forced
        if (forced) {
            show()
        }
    }

    fun updateMeasuredHeight(heightDp: Dp) {
        if (heightDp > 0.dp) {
            navBarTotalHeightDp = heightDp
        }
    }

    fun show() {
        isVisible = true
        accumulatedDeltaPx = 0f
    }

    fun onDestinationChanged() {
        isVisible = true
        accumulatedDeltaPx = 0f
        estimatedScrollOffsetPx = 0f
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (forceVisible) {
                if (!isVisible) show()
                return Offset.Zero
            }
            if (source != NestedScrollSource.UserInput) return Offset.Zero

            val dy = available.y
            if (dy == 0f) return Offset.Zero

            // Reset accumulator on direction reversal so tiny jitter never triggers toggles
            if ((dy < 0f && accumulatedDeltaPx > 0f) || (dy > 0f && accumulatedDeltaPx < 0f)) {
                accumulatedDeltaPx = 0f
            }
            accumulatedDeltaPx += dy

            if (accumulatedDeltaPx <= -thresholdPx) {
                isVisible = false
                accumulatedDeltaPx = 0f
            } else if (accumulatedDeltaPx >= thresholdPx) {
                isVisible = true
                accumulatedDeltaPx = 0f
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            if (forceVisible) {
                if (!isVisible) show()
                return Offset.Zero
            }

            // Track approximate scroll offset from top
            estimatedScrollOffsetPx = (estimatedScrollOffsetPx - consumed.y).coerceAtLeast(0f)

            // 1. Content is not scrollable (consumed == 0 on drag) -> always visible
            if (consumed.y == 0f && available.y != 0f) {
                show()
                return Offset.Zero
            }

            // 2. Reached the very top of the list -> always visible
            if (estimatedScrollOffsetPx <= 2f || available.y > 1f) {
                show()
                return Offset.Zero
            }

            // 3. Reached the very end of the list (unconsumed downward scroll remaining) -> always visible
            if (available.y < -1f) {
                show()
                return Offset.Zero
            }

            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (forceVisible) {
                show()
                return Velocity.Zero
            }
            // If a fling reached the very top or very bottom edge, leftover velocity remains
            if (available.y < -50f || available.y > 50f) {
                show()
            }
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberNavBarVisibilityState(): NavBarVisibilityState {
    val density = LocalDensity.current
    val thresholdPx = with(density) { CreamInkSpacing.navBarHideThreshold.toPx() }
    return remember(thresholdPx) { NavBarVisibilityState(thresholdPx) }
}

/**
 * Observes Android AccessibilityManager to detect TalkBack or any touch-exploration service.
 * When active, the floating nav bar must remain permanently visible.
 */
@Composable
fun rememberAccessibilityTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) {
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    }

    fun queryActive(am: AccessibilityManager?): Boolean {
        if (am == null || !am.isEnabled) return false
        if (am.isTouchExplorationEnabled) return true
        return try {
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_SPOKEN).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    var active by remember(manager) { mutableStateOf(queryActive(manager)) }

    DisposableEffect(manager) {
        if (manager == null) return@DisposableEffect onDispose { }
        val stateListener = AccessibilityManager.AccessibilityStateChangeListener {
            active = queryActive(manager)
        }
        val touchListener = AccessibilityManager.TouchExplorationStateChangeListener {
            active = queryActive(manager)
        }
        manager.addAccessibilityStateChangeListener(stateListener)
        manager.addTouchExplorationStateChangeListener(touchListener)
        onDispose {
            manager.removeAccessibilityStateChangeListener(stateListener)
            manager.removeTouchExplorationStateChangeListener(touchListener)
        }
    }

    return active
}
