package com.example.core.bridge

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class VectorBridgeClient(private val context: Context) {

    private val localFallbackPrefs: SharedPreferences =
        context.getSharedPreferences("cum_vector_bridge_local", Context.MODE_PRIVATE)

    @Volatile
    private var boundService: XposedService? = null

    @Volatile
    private var remotePrefs: SharedPreferences? = null

    private val _status = MutableStateFlow(VectorServiceStatus())
    val status: StateFlow<VectorServiceStatus> = _status.asStateFlow()

    private val _hookSettings = MutableStateFlow(readSettingsFrom(localFallbackPrefs))
    val hookSettings: StateFlow<SystemHookSettings> = _hookSettings.asStateFlow()

    private var listenerRegistered = false

    fun initialize() {
        if (listenerRegistered) return
        listenerRegistered = true

        // Always disarm any stale armed state leftover from a previous boot
        val sanitizedLocal = readSettingsFrom(localFallbackPrefs)
        _hookSettings.value = sanitizedLocal
        writeSettingsTo(localFallbackPrefs, sanitizedLocal)

        runCatching {
            XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
                override fun onServiceBind(service: XposedService) {
                    boundService = service
                    val prefs = runCatching {
                        service.getRemotePreferences(VectorBridgeContract.BRIDGE_PREFS_NAME)
                    }.getOrNull()
                    remotePrefs = prefs

                    if (prefs != null) {
                        if (!prefs.contains(VectorBridgeContract.KEY_HOOK_ENABLED)) {
                            writeSettingsTo(prefs, _hookSettings.value)
                        } else {
                            val synced = readSettingsFrom(prefs)
                            _hookSettings.value = synced
                            writeSettingsTo(localFallbackPrefs, synced)
                            // Ensure stale RemotePreferences from last boot is explicitly disarmed
                            if (!synced.hookEnabled && prefs.getBoolean(VectorBridgeContract.KEY_HOOK_ENABLED, false)) {
                                writeSettingsTo(prefs, synced)
                            }
                        }
                    }

                    val scopes = runCatching { service.scope.toSet() }.getOrDefault(emptySet())
                    _status.update {
                        it.copy(
                            isServiceBound = true,
                            frameworkName = runCatching { service.frameworkName }.getOrDefault("Vector / Xposed"),
                            frameworkVersion = runCatching { service.frameworkVersion }.getOrDefault("?"),
                            apiVersion = runCatching { service.apiVersion }.getOrDefault(0),
                            grantedScopes = scopes
                        )
                    }
                    runVerificationProbe()
                }

                override fun onServiceDied(service: XposedService) {
                    boundService = null
                    remotePrefs = null
                    _status.update {
                        it.copy(
                            isServiceBound = false,
                            diagnosticSummary = "XposedService binder disconnected."
                        )
                    }
                }
            })
        }.onFailure { err ->
            Log.w("VectorBridgeClient", "XposedServiceHelper unavailable", err)
        }
    }

    fun updateSystemUiHeartbeat(hooked: Boolean, detail: String) {
        _status.update {
            it.copy(
                systemUiHookActive = hooked,
                systemUiDetail = detail
            )
        }
    }

    fun runVerificationProbe(): VectorServiceStatus {
        val pm = context.packageManager
        val pkg = context.packageName

        val selfHooked = runCatching { VectorSelfHookProbe.isModuleHooked() }.getOrDefault(false)
        val systemServerOk = runCatching {
            pm.checkPermission(VectorBridgeContract.PROBE_SYSTEM_SERVER, pkg) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val inputHookOk = runCatching {
            pm.checkPermission(VectorBridgeContract.PROBE_INPUT_HOOK, pkg) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val systemUiProbeOk = runCatching {
            pm.checkPermission(VectorBridgeContract.PROBE_SYSTEMUI_HOOK, pkg) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        runCatching {
            context.sendBroadcast(
                Intent(VectorBridgeContract.ACTION_PING_SYSTEMUI).setPackage("com.android.systemui")
            )
        }

        val svc = boundService
        val scopes = if (svc != null) runCatching { svc.scope.toSet() }.getOrDefault(emptySet()) else emptySet()

        val summary = buildString {
            when {
                systemServerOk && inputHookOk -> {
                    append("Vector system_server & input hooks verified active.")
                }
                svc != null && !scopes.contains("android") -> {
                    append("Vector service bound, but 'android' (System Framework) scope is missing.")
                }
                svc != null -> {
                    append("Vector service bound (API ${runCatching { svc.apiVersion }.getOrDefault(0)}), waiting for system_server reboot/hook activation.")
                }
                selfHooked -> {
                    append("Self-hook active, but XposedService / system_server did not respond.")
                }
                else -> {
                    append("Module not active in Vector / LSPosed (running in standard unprivileged app mode).")
                }
            }
        }

        val updated = _status.value.copy(
            isServiceBound = svc != null,
            frameworkName = svc?.let { runCatching { it.frameworkName }.getOrNull() } ?: _status.value.frameworkName,
            frameworkVersion = svc?.let { runCatching { it.frameworkVersion }.getOrNull() } ?: _status.value.frameworkVersion,
            apiVersion = svc?.let { runCatching { it.apiVersion }.getOrNull() } ?: _status.value.apiVersion,
            grantedScopes = if (svc != null) scopes else _status.value.grantedScopes,
            selfHookInjected = selfHooked,
            systemServerHookActive = systemServerOk,
            inputHookActive = inputHookOk,
            systemUiHookActive = _status.value.systemUiHookActive || systemUiProbeOk,
            lastVerifiedMillis = System.currentTimeMillis(),
            diagnosticSummary = summary
        )
        _status.value = updated
        return updated
    }

    fun executePrivilegedTest(action: SystemGestureAction): Result<String> {
        val perm = when (action) {
            SystemGestureAction.SYSTEM_BACK -> VectorBridgeContract.EXEC_SYSTEM_BACK
            SystemGestureAction.SYSTEM_HOME -> VectorBridgeContract.EXEC_SYSTEM_HOME
            SystemGestureAction.SYSTEM_RECENTS,
            SystemGestureAction.CUM_VERTICAL_RECENTS -> VectorBridgeContract.EXEC_SYSTEM_RECENTS
            SystemGestureAction.NONE -> return Result.failure(IllegalArgumentException("Action is disabled"))
        }

        val code = runCatching {
            context.packageManager.checkPermission(perm, context.packageName)
        }.getOrDefault(PackageManager.PERMISSION_DENIED)

        return if (code == PackageManager.PERMISSION_GRANTED) {
            Result.success("SUCCESS: system_server executed ${action.label}")
        } else {
            Result.failure(
                IllegalStateException(
                    "FAILED: system_server hook did not intercept ${action.label}. Enable CuM for 'android' + 'com.android.systemui' in Vector and reboot."
                )
            )
        }
    }

    fun requestMissingScopes(onResult: (String) -> Unit) {
        val svc = boundService
        if (svc == null) {
            onResult("Vector / XposedService is not bound. Enable CuM inside Vector / LSPosed Manager first.")
            return
        }
        val needed = listOf("android", "com.android.systemui", VectorBridgeContract.APP_PACKAGE)
            .filterNot { svc.scope.contains(it) }
        if (needed.isEmpty()) {
            onResult("All required scopes (android, com.android.systemui) are already granted.")
            return
        }
        runCatching {
            svc.requestScope(needed, object : XposedService.OnScopeEventListener {
                override fun onScopeRequestApproved(approved: MutableList<String>) {
                    _status.update { it.copy(grantedScopes = svc.scope.toSet()) }
                    onResult("Approved scopes: ${approved.joinToString()}")
                }

                override fun onScopeRequestFailed(message: String) {
                    onResult("Scope request failed: $message")
                }
            })
        }.onFailure { err ->
            onResult("Unable to request scopes: ${err.localizedMessage}")
        }
    }

    fun updateHookSettings(transform: (SystemHookSettings) -> SystemHookSettings) {
        val next = transform(_hookSettings.value)
        _hookSettings.value = next
        writeSettingsTo(localFallbackPrefs, next)
        remotePrefs?.let { writeSettingsTo(it, next) }
    }

    private fun currentBootCount(): Int {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
    }

    private fun currentBootWallTimeMs(): Long {
        return (System.currentTimeMillis() - SystemClock.elapsedRealtime()).coerceAtLeast(1L)
    }

    private fun readSettingsFrom(prefs: SharedPreferences): SystemHookSettings {
        val rawEnabled = prefs.getBoolean(VectorBridgeContract.KEY_HOOK_ENABLED, false)
        val armedBootCount = prefs.getInt(VectorBridgeContract.KEY_ARMED_BOOT_COUNT, -1)
        val armedWallMs = prefs.getLong(VectorBridgeContract.KEY_ARMED_WALL_TIME_MS, 0L)
        val armedThisBoot = VectorBridgeContract.isSessionArmedForBoot(
            hookEnabled = rawEnabled,
            armedBootCount = armedBootCount,
            currentBootCount = currentBootCount(),
            armedWallTimeMs = armedWallMs,
            currentBootWallTimeMs = currentBootWallTimeMs()
        )
        return SystemHookSettings(
            hookEnabled = armedThisBoot,
            disableNativeEdgeBack = prefs.getBoolean(VectorBridgeContract.KEY_DISABLE_NATIVE_EDGE_BACK, true),
            disableNativeBottomNav = prefs.getBoolean(VectorBridgeContract.KEY_DISABLE_NATIVE_BOTTOM_NAV, false),
            edgeZoneDp = prefs.getFloat(VectorBridgeContract.KEY_EDGE_ZONE_DP, 26f),
            bottomZoneDp = prefs.getFloat(VectorBridgeContract.KEY_BOTTOM_ZONE_DP, 28f),
            swipeThresholdDp = prefs.getFloat(VectorBridgeContract.KEY_SWIPE_THRESHOLD_DP, 44f),
            leftEdgeAction = parseAction(prefs.getString(VectorBridgeContract.KEY_LEFT_ACTION, null), SystemGestureAction.SYSTEM_BACK),
            rightEdgeAction = parseAction(prefs.getString(VectorBridgeContract.KEY_RIGHT_ACTION, null), SystemGestureAction.SYSTEM_BACK),
            bottomEdgeAction = parseAction(prefs.getString(VectorBridgeContract.KEY_BOTTOM_ACTION, null), SystemGestureAction.CUM_VERTICAL_RECENTS)
        )
    }

    private fun writeSettingsTo(prefs: SharedPreferences, settings: SystemHookSettings) {
        val bootCount = if (settings.hookEnabled) currentBootCount() else -1
        val armedWall = if (settings.hookEnabled) System.currentTimeMillis() else 0L
        prefs.edit()
            .putBoolean(VectorBridgeContract.KEY_HOOK_ENABLED, settings.hookEnabled)
            .putInt(VectorBridgeContract.KEY_ARMED_BOOT_COUNT, bootCount)
            .putLong(VectorBridgeContract.KEY_ARMED_WALL_TIME_MS, armedWall)
            .putBoolean(VectorBridgeContract.KEY_DISABLE_NATIVE_EDGE_BACK, settings.disableNativeEdgeBack)
            .putBoolean(VectorBridgeContract.KEY_DISABLE_NATIVE_BOTTOM_NAV, settings.disableNativeBottomNav)
            .putFloat(VectorBridgeContract.KEY_EDGE_ZONE_DP, settings.edgeZoneDp)
            .putFloat(VectorBridgeContract.KEY_BOTTOM_ZONE_DP, settings.bottomZoneDp)
            .putFloat(VectorBridgeContract.KEY_SWIPE_THRESHOLD_DP, settings.swipeThresholdDp)
            .putString(VectorBridgeContract.KEY_LEFT_ACTION, settings.leftEdgeAction.name)
            .putString(VectorBridgeContract.KEY_RIGHT_ACTION, settings.rightEdgeAction.name)
            .putString(VectorBridgeContract.KEY_BOTTOM_ACTION, settings.bottomEdgeAction.name)
            .apply()
    }

    private fun parseAction(raw: String?, fallback: SystemGestureAction): SystemGestureAction {
        if (raw.isNullOrBlank()) return fallback
        return SystemGestureAction.entries.firstOrNull { it.name == raw } ?: fallback
    }
}
