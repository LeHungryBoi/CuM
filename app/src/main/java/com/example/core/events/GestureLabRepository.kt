package com.example.core.events

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gestureLabDataStore: DataStore<Preferences> by preferencesDataStore(name = "cum_gesture_lab")

class GestureLabRepository(private val context: Context) {

    private object Keys {
        val EDGE_ZONE_DP = floatPreferencesKey("edge_zone_dp")
        val COMMIT_THRESHOLD = floatPreferencesKey("commit_threshold")
        val SPRING_STIFFNESS = floatPreferencesKey("spring_stiffness")
        val DAMPING_RATIO = floatPreferencesKey("damping_ratio")
        val SHOW_HUD = booleanPreferencesKey("show_hud")
        val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
        val OVERLAY_ARMED_BOOT_COUNT = intPreferencesKey("overlay_armed_boot_count")
        val OVERLAY_ARMED_WALL_MS = longPreferencesKey("overlay_armed_wall_ms")
        val IN_APP_RESCUE_PILL_ENABLED = booleanPreferencesKey("in_app_rescue_pill_enabled")
    }

    val config: Flow<GestureLabConfig> = context.gestureLabDataStore.data.map { prefs ->
        GestureLabConfig(
            edgeZoneWidthDp = prefs[Keys.EDGE_ZONE_DP] ?: 28f,
            commitThreshold = prefs[Keys.COMMIT_THRESHOLD] ?: 0.34f,
            transitionSpringStiffness = prefs[Keys.SPRING_STIFFNESS] ?: 420f,
            transitionDampingRatio = prefs[Keys.DAMPING_RATIO] ?: 0.82f,
            showTelemetryHud = prefs[Keys.SHOW_HUD] ?: false,
            floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: false,
            overlayArmedBootCount = prefs[Keys.OVERLAY_ARMED_BOOT_COUNT] ?: -1,
            overlayArmedWallTimeMs = prefs[Keys.OVERLAY_ARMED_WALL_MS] ?: 0L,
            inAppRescuePillEnabled = prefs[Keys.IN_APP_RESCUE_PILL_ENABLED] ?: true
        )
    }

    suspend fun updateConfig(transform: (GestureLabConfig) -> GestureLabConfig) {
        context.gestureLabDataStore.edit { prefs ->
            val current = GestureLabConfig(
                edgeZoneWidthDp = prefs[Keys.EDGE_ZONE_DP] ?: 28f,
                commitThreshold = prefs[Keys.COMMIT_THRESHOLD] ?: 0.34f,
                transitionSpringStiffness = prefs[Keys.SPRING_STIFFNESS] ?: 420f,
                transitionDampingRatio = prefs[Keys.DAMPING_RATIO] ?: 0.82f,
                showTelemetryHud = prefs[Keys.SHOW_HUD] ?: false,
                floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: false,
                overlayArmedBootCount = prefs[Keys.OVERLAY_ARMED_BOOT_COUNT] ?: -1,
                overlayArmedWallTimeMs = prefs[Keys.OVERLAY_ARMED_WALL_MS] ?: 0L,
                inAppRescuePillEnabled = prefs[Keys.IN_APP_RESCUE_PILL_ENABLED] ?: true
            )
            val next = transform(current)
            prefs[Keys.EDGE_ZONE_DP] = next.edgeZoneWidthDp.coerceIn(12f, 64f)
            prefs[Keys.COMMIT_THRESHOLD] = next.commitThreshold.coerceIn(0.15f, 0.75f)
            prefs[Keys.SPRING_STIFFNESS] = next.transitionSpringStiffness.coerceIn(180f, 900f)
            prefs[Keys.DAMPING_RATIO] = next.transitionDampingRatio.coerceIn(0.45f, 1.0f)
            prefs[Keys.SHOW_HUD] = next.showTelemetryHud
            prefs[Keys.FLOATING_OVERLAY_ENABLED] = next.floatingOverlayEnabled
            prefs[Keys.OVERLAY_ARMED_BOOT_COUNT] = next.overlayArmedBootCount
            prefs[Keys.OVERLAY_ARMED_WALL_MS] = next.overlayArmedWallTimeMs
            prefs[Keys.IN_APP_RESCUE_PILL_ENABLED] = next.inAppRescuePillEnabled
        }
    }
}
