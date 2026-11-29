package com.example.core.bridge

import kotlinx.serialization.Serializable

object VectorBridgeContract {
    const val APP_PACKAGE = "com.aistudio.cumlauncher.vkmqrx"
    const val BRIDGE_PREFS_NAME = "cum_vector_bridge"

    // Synchronous PackageManager.checkPermission probes handled by system_server hook
    const val PROBE_SYSTEM_SERVER = "$APP_PACKAGE.PROBE_SYSTEM_SERVER"
    const val PROBE_INPUT_HOOK = "$APP_PACKAGE.PROBE_INPUT_HOOK"
    const val PROBE_REMOTE_PREFS_READY = "$APP_PACKAGE.PROBE_REMOTE_PREFS_READY"

    // Synchronous privileged action test commands handled by system_server hook
    const val EXEC_SYSTEM_BACK = "$APP_PACKAGE.EXEC_SYSTEM_BACK"
    const val EXEC_SYSTEM_HOME = "$APP_PACKAGE.EXEC_SYSTEM_HOME"
    const val EXEC_SYSTEM_RECENTS = "$APP_PACKAGE.EXEC_SYSTEM_RECENTS"

    // Discrete IPC broadcasts / activity launch actions
    const val ACTION_GESTURE_EVENT = "$APP_PACKAGE.ACTION_GESTURE_EVENT"
    const val ACTION_SYSTEMUI_HEARTBEAT = "$APP_PACKAGE.ACTION_SYSTEMUI_HEARTBEAT"
    const val ACTION_PING_SYSTEMUI = "$APP_PACKAGE.ACTION_PING_SYSTEMUI"
    const val ACTION_OPEN_CUM_RECENTS = "$APP_PACKAGE.ACTION_OPEN_CUM_RECENTS"
    const val ACTION_OPEN_GESTURE_LAB = "$APP_PACKAGE.ACTION_OPEN_GESTURE_LAB"

    const val EXTRA_EVENT_TYPE = "event_type"
    const val EXTRA_SOURCE = "source"
    const val EXTRA_PROGRESS = "progress"
    const val EXTRA_DETAIL = "detail"
    const val EXTRA_SYSTEMUI_HOOKED = "systemui_hooked"
    const val EXTRA_SYSTEMUI_DETAIL = "systemui_detail"

    // RemotePreferences keys (written by app via XposedService, read by system_server & SystemUI)
    const val KEY_HOOK_ENABLED = "hook_enabled"
    const val KEY_ARMED_BOOT_COUNT = "armed_boot_count"
    const val KEY_ARMED_WALL_TIME_MS = "armed_wall_time_ms"
    const val KEY_DISABLE_NATIVE_EDGE_BACK = "disable_native_edge_back"
    const val KEY_DISABLE_NATIVE_BOTTOM_NAV = "disable_native_bottom_nav"
    const val KEY_EDGE_ZONE_DP = "edge_zone_dp"
    const val KEY_BOTTOM_ZONE_DP = "bottom_zone_dp"
    const val KEY_SWIPE_THRESHOLD_DP = "swipe_threshold_dp"
    const val KEY_LEFT_ACTION = "left_edge_action"
    const val KEY_RIGHT_ACTION = "right_edge_action"
    const val KEY_BOTTOM_ACTION = "bottom_edge_action"

    fun isSessionArmedForBoot(
        hookEnabled: Boolean,
        armedBootCount: Int,
        currentBootCount: Int,
        armedWallTimeMs: Long,
        currentBootWallTimeMs: Long
    ): Boolean {
        if (!hookEnabled) return false
        if (armedWallTimeMs <= 0L) return false
        if (currentBootCount > 0) {
            return armedBootCount == currentBootCount
        }
        return currentBootWallTimeMs > 0L && armedWallTimeMs >= currentBootWallTimeMs
    }
}

@Serializable
enum class SystemGestureAction(val label: String) {
    NONE("Disabled"),
    SYSTEM_BACK("System Back"),
    SYSTEM_HOME("System Home"),
    SYSTEM_RECENTS("System Recents"),
    CUM_VERTICAL_RECENTS("CuM Vertical Recents")
}

@Serializable
data class SystemHookSettings(
    val hookEnabled: Boolean = false,
    val disableNativeEdgeBack: Boolean = true,
    val disableNativeBottomNav: Boolean = false,
    val edgeZoneDp: Float = 26f,
    val bottomZoneDp: Float = 28f,
    val swipeThresholdDp: Float = 44f,
    val leftEdgeAction: SystemGestureAction = SystemGestureAction.SYSTEM_BACK,
    val rightEdgeAction: SystemGestureAction = SystemGestureAction.SYSTEM_BACK,
    val bottomEdgeAction: SystemGestureAction = SystemGestureAction.CUM_VERTICAL_RECENTS
)
