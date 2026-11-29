package com.example.core.bridge

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class VectorBridgeClient(private val context: Context) {

    // Xposed's service provider is Direct-Boot aware. Do not touch credential-protected
    // preferences until the user has unlocked after boot.
    private val localFallbackPrefs: SharedPreferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        context.getSharedPreferences("cum_vector_bridge_local", Context.MODE_PRIVATE)
    }

    @Volatile
    private var boundService: XposedService? = null

    @Volatile
    private var remotePrefs: SharedPreferences? = null

    private val _status = MutableStateFlow(VectorServiceStatus())
    val status: StateFlow<VectorServiceStatus> = _status.asStateFlow()

    private val _hookSettings = MutableStateFlow(SystemHookSettings())
    val hookSettings: StateFlow<SystemHookSettings> = _hookSettings.asStateFlow()

    @Volatile
    private var listenerRegistered = false

    @Volatile
    private var listenerRegistrationInProgress = false

    @Volatile
    private var localSettingsLoaded = false

    private val listenerLock = Any()
    private val settingsLock = Any()

    fun initialize() {
        synchronized(listenerLock) {
            if (listenerRegistered || listenerRegistrationInProgress) return
            listenerRegistrationInProgress = true
        }

        // Safe before first unlock: this is where Vector can deliver its service binder.
        runCatching { ensureLocalSettingsLoaded() }
            .onFailure { Log.w("VectorBridgeClient", "Local settings deferred after initialization error", it) }

        val registration = runCatching {
            XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
                override fun onServiceBind(service: XposedService) {
                    boundService = service
                    val prefs = runCatching {
                        service.getRemotePreferences(VectorBridgeContract.BRIDGE_PREFS_NAME)
                    }.onFailure {
                        Log.w("VectorBridgeClient", "RemotePreferences unavailable during service bind; will retry after unlock", it)
                    }.getOrNull()
                    remotePrefs = prefs

                    // RemotePreferences availability before unlock is framework-dependent.
                    // Defer all preference reads/writes until the user is unlocked.
                    if (prefs != null && ensureLocalSettingsLoaded()) {
                        syncRemotePreferences(prefs)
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
                    if (boundService === service) {
                        boundService = null
                        remotePrefs = null
                    }
                    _status.update {
                        it.copy(
                            isServiceBound = false,
                            selfHookInjected = false,
                            systemServerHookActive = false,
                            inputHookActive = false,
                            remotePreferencesReady = false,
                            systemUiHookActive = false,
                            systemUiDetail = "Awaiting a fresh SystemUI heartbeat",
                            diagnosticSummary = "XposedService binder disconnected; hook state is unverified."
                        )
                    }
                }
            })
        }

        synchronized(listenerLock) {
            listenerRegistrationInProgress = false
            listenerRegistered = registration.isSuccess
        }
        registration.onFailure { err ->
            Log.w("VectorBridgeClient", "XposedServiceHelper unavailable; a later verification will retry", err)
        }
    }

    private fun isUserUnlocked(): Boolean {
        return runCatching {
            val userManager = context.getSystemService(UserManager::class.java) ?: return false
            userManager.isUserUnlocked
        }.getOrDefault(false)
    }

    /**
     * Credential-protected local preferences are intentionally deferred until first unlock.
     * Vector's XposedProvider can start the module Application before that point.
     */
    private fun ensureLocalSettingsLoaded(): Boolean {
        if (!isUserUnlocked()) return false
        if (localSettingsLoaded) return true

        synchronized(settingsLock) {
            if (!localSettingsLoaded) {
                val sanitizedLocal = readSettingsFrom(localFallbackPrefs)
                _hookSettings.value = sanitizedLocal
                writeSettingsTo(localFallbackPrefs, sanitizedLocal)
                localSettingsLoaded = true
                remotePrefs?.let(::syncRemotePreferences)
            }
        }
        return true
    }

    private fun refreshRemotePreferencesAfterUnlock() {
        if (!isUserUnlocked()) return

        remotePrefs?.let(::syncRemotePreferences)
        if (remotePrefs != null) return

        val service = boundService ?: return
        val prefs = runCatching {
            service.getRemotePreferences(VectorBridgeContract.BRIDGE_PREFS_NAME)
        }.onFailure {
            Log.w("VectorBridgeClient", "RemotePreferences still unavailable after unlock; will retry", it)
        }.getOrNull() ?: return
        remotePrefs = prefs
        syncRemotePreferences(prefs)
    }

    private fun syncRemotePreferences(prefs: SharedPreferences) {
        if (!isUserUnlocked()) return

        runCatching {
            if (!prefs.contains(VectorBridgeContract.KEY_HOOK_ENABLED)) {
                writeSettingsTo(prefs, _hookSettings.value)
                return@runCatching
            }

            val synced = readSettingsFrom(prefs)
            _hookSettings.value = synced
            writeSettingsTo(localFallbackPrefs, synced)

            // Explicitly persist the fail-closed state when a previous boot's arm token is stale.
            if (!synced.hookEnabled && prefs.getBoolean(VectorBridgeContract.KEY_HOOK_ENABLED, false)) {
                writeSettingsTo(prefs, synced)
            }
        }.onFailure {
            if (remotePrefs === prefs) remotePrefs = null
            Log.w("VectorBridgeClient", "RemotePreferences sync failed; a later verification will retry", it)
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
        if (!listenerRegistered) initialize()
        ensureLocalSettingsLoaded()
        refreshRemotePreferencesAfterUnlock()

        val pm = context.packageManager
        val pkg = context.packageName

        val selfHooked = runCatching { VectorSelfHookProbe.isModuleHooked() }.getOrDefault(false)
        val systemServerOk = runCatching {
            pm.checkPermission(VectorBridgeContract.PROBE_SYSTEM_SERVER, pkg) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val inputHookOk = runCatching {
            pm.checkPermission(VectorBridgeContract.PROBE_INPUT_HOOK, pkg) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val remotePrefsOk = runCatching {
            pm.checkPermission(VectorBridgeContract.PROBE_REMOTE_PREFS_READY, pkg) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        // SystemUI runs in a separate process. Its hook state is reported by the heartbeat,
        // not by a system_server permission probe (which cannot see SystemUI's static fields).
        _status.update {
            it.copy(
                systemUiHookActive = false,
                systemUiDetail = "Waiting for a fresh SystemUI heartbeat"
            )
        }

        runCatching {
            context.sendBroadcast(
                Intent(VectorBridgeContract.ACTION_PING_SYSTEMUI).setPackage("com.android.systemui")
            )
        }

        val svc = boundService
        val scopes = if (svc != null) runCatching { svc.scope.toSet() }.getOrDefault(emptySet()) else emptySet()

        val apiVersion = svc?.let { runCatching { it.apiVersion }.getOrDefault(0) } ?: 0
        val summary = buildString {
            when {
                svc == null && selfHooked -> append("CuM is injected in its own process, but the Vector service binder is unavailable.")
                svc == null -> append("No XposedService binder. Confirm CuM is enabled as a module in Vector and relaunch after reboot.")
                apiVersion < 102 -> append("Framework API $apiVersion detected; this build requires libxposed API 102 (Vector 2.2+).")
                !scopes.contains("android") -> append("Vector service is bound, but the 'android' (system_server) scope is missing.")
                !systemServerOk -> append("Service is bound, but the system_server verification hook did not answer. Inspect Vector module-load logs and reboot after changing scopes.")
                !inputHookOk -> append("system_server answered, but PointerEventDispatcher was not hooked on this ROM. Inspect CuM-Vector hook-install logs.")
                !remotePrefsOk -> append("system_server hooks are installed, but RemotePreferences has not synchronized yet. Check the module's service logs.")
                else -> append("Vector API $apiVersion: system_server, input hook, and RemotePreferences verified.")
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
            remotePreferencesReady = remotePrefsOk,
            systemUiHookActive = _status.value.systemUiHookActive,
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
            Result.success("QUEUED: system_server accepted ${action.label}; confirm the Android action actually occurred.")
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
        if (!ensureLocalSettingsLoaded()) {
            Log.w("VectorBridgeClient", "Ignoring hook-setting update before user unlock")
            return
        }
        val next = transform(_hookSettings.value)
        _hookSettings.value = next
        runCatching { writeSettingsTo(localFallbackPrefs, next) }
            .onFailure { Log.w("VectorBridgeClient", "Unable to persist local hook settings", it) }
        remotePrefs?.let { prefs ->
            runCatching { writeSettingsTo(prefs, next) }
                .onFailure {
                    remotePrefs = null
                    Log.w("VectorBridgeClient", "Unable to update RemotePreferences; it will be reacquired", it)
                }
        }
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
