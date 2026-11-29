package com.example.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CumApplication
import com.example.core.apps.InstalledAppInfo
import com.example.core.apps.InstalledAppsRepository
import com.example.core.backup.CumBackupManager
import com.example.core.bridge.SystemGestureAction
import com.example.core.bridge.SystemHookSettings
import com.example.core.bridge.VectorBridgeClient
import com.example.core.bridge.VectorBridgeContract
import com.example.core.bridge.VectorServiceStatus
import com.example.core.events.CumEventBus
import com.example.core.events.CumEventRecord
import com.example.core.events.CumEventType
import com.example.core.events.GestureLabConfig
import com.example.core.events.GestureLabRepository
import com.example.core.events.SourceBounds
import com.example.core.launcher.LauncherSettings
import com.example.core.launcher.LauncherWorkspaceRepository
import com.example.core.launcher.LauncherWorkspaceState
import com.example.core.launcher.PinnedShortcut
import com.example.core.recents.RecentTaskSession
import com.example.core.recents.RecentTasksRepository
import com.example.core.wallpaper.BuiltinWallpaper
import com.example.core.wallpaper.PagedWallpaperRepository
import com.example.core.wallpaper.PagedWallpaperState
import com.example.core.wallpaper.WallpaperBlendMode
import com.example.overlay.FloatingRescueService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class CumViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CumApplication
    val eventBus: CumEventBus = app.eventBus
    private val vectorBridge: VectorBridgeClient = app.vectorBridge

    private val appsRepo = InstalledAppsRepository(application)
    private val launcherRepo = LauncherWorkspaceRepository(application)
    private val wallpaperRepo = PagedWallpaperRepository(application)
    private val recentsRepo = RecentTasksRepository(application)
    private val gestureLabRepo = GestureLabRepository(application)
    private val backupManager = CumBackupManager(application, launcherRepo, wallpaperRepo)

    val workspaceState: StateFlow<LauncherWorkspaceState> = launcherRepo.state
    val wallpaperState: StateFlow<PagedWallpaperState> = wallpaperRepo.state
    val recentSessions: StateFlow<List<RecentTaskSession>> = recentsRepo.sessions
    val eventHistory: StateFlow<List<CumEventRecord>> = eventBus.history
    val vectorStatus: StateFlow<VectorServiceStatus> = vectorBridge.status
    val systemHookSettings: StateFlow<SystemHookSettings> = vectorBridge.hookSettings

    val gestureConfig: StateFlow<GestureLabConfig> = gestureLabRepo.config.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GestureLabConfig()
    )

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    val isFloatingOverlayRunning: StateFlow<Boolean> = FloatingRescueService.isRunning

    private val _hasOverlayPermission = MutableStateFlow(FloatingRescueService.hasOverlayPermission(application))
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    private val _isDefaultHome = MutableStateFlow(false)
    val isDefaultHome: StateFlow<Boolean> = _isDefaultHome.asStateFlow()

    private val _lastActionTestOutcome = MutableStateFlow<Pair<Boolean, String>?>(null)
    val lastActionTestOutcome: StateFlow<Pair<Boolean, String>?> = _lastActionTestOutcome.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    init {
        viewModelScope.launch {
            val apps = appsRepo.loadLaunchableApps()
            _installedApps.value = apps
            launcherRepo.initialize(apps)
            wallpaperRepo.initialize()
            wallpaperRepo.ensurePagesCount(launcherRepo.state.value.pages.size)
            recentsRepo.initialize()
            refreshDefaultHomeStatus()
            val cfg = gestureLabRepo.config.first()
            val overlayArmedThisBoot = isOverlayArmedThisBoot(cfg)
            if (cfg.floatingOverlayEnabled && !overlayArmedThisBoot) {
                gestureLabRepo.updateConfig {
                    it.copy(
                        floatingOverlayEnabled = false,
                        overlayArmedBootCount = -1,
                        overlayArmedWallTimeMs = 0L
                    )
                }
            }
            refreshOverlayStatus(autoStartIfEnabled = overlayArmedThisBoot)
            vectorBridge.runVerificationProbe()
            _isInitializing.value = false
        }
    }

    fun refreshInstalledAppsAndHomeStatus() {
        viewModelScope.launch {
            _installedApps.value = appsRepo.loadLaunchableApps()
            refreshDefaultHomeStatus()
        }
    }

    fun refreshDefaultHomeStatus() {
        _isDefaultHome.value = appsRepo.isDefaultHomeApp()
    }

    fun openDefaultHomeSettings() {
        appsRepo.openDefaultHomeSettings()
    }

    fun onSystemHomeIntentReceived() {
        _pendingRoute.value = "home"
        eventBus.emit(
            type = CumEventType.HOME_REQUESTED,
            source = "SystemIntent",
            detail = "CATEGORY_HOME delivered to MainActivity"
        )
    }

    fun onSystemOpenRecentsRequested() {
        _pendingRoute.value = "recents"
        eventBus.emit(
            type = CumEventType.RECENTS_REQUESTED,
            source = "VectorHook",
            detail = "System gesture hook requested CuM Vertical Recents"
        )
    }

    fun onOpenGestureLabRequested() {
        _pendingRoute.value = "gesture_lab"
    }

    fun consumePendingRoute() {
        _pendingRoute.value = null
    }

    private fun currentBootCount(): Int {
        return runCatching {
            Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
    }

    private fun currentBootWallTimeMs(): Long {
        return (System.currentTimeMillis() - SystemClock.elapsedRealtime()).coerceAtLeast(1L)
    }

    private fun isOverlayArmedThisBoot(cfg: GestureLabConfig): Boolean {
        return VectorBridgeContract.isSessionArmedForBoot(
            hookEnabled = cfg.floatingOverlayEnabled,
            armedBootCount = cfg.overlayArmedBootCount,
            currentBootCount = currentBootCount(),
            armedWallTimeMs = cfg.overlayArmedWallTimeMs,
            currentBootWallTimeMs = currentBootWallTimeMs()
        )
    }

    fun refreshOverlayStatus(autoStartIfEnabled: Boolean = isOverlayArmedThisBoot(gestureConfig.value)) {
        val granted = FloatingRescueService.hasOverlayPermission(app)
        _hasOverlayPermission.value = granted
        if (granted && autoStartIfEnabled && !FloatingRescueService.isRunning.value) {
            FloatingRescueService.start(app)
        }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        val bootCount = if (enabled) currentBootCount() else -1
        val armedWall = if (enabled) System.currentTimeMillis() else 0L
        viewModelScope.launch {
            gestureLabRepo.updateConfig {
                it.copy(
                    floatingOverlayEnabled = enabled,
                    overlayArmedBootCount = bootCount,
                    overlayArmedWallTimeMs = armedWall
                )
            }
        }
        val granted = FloatingRescueService.hasOverlayPermission(app)
        _hasOverlayPermission.value = granted
        if (enabled) {
            if (granted) {
                FloatingRescueService.start(app)
                _statusBanner.value = "Floating Rescue Button active over all apps"
            } else {
                FloatingRescueService.openOverlayPermissionSettings(app)
                _statusBanner.value = "Allow 'Display over other apps' so the Floating Rescue Button works everywhere."
            }
        } else {
            FloatingRescueService.stop(app)
            _statusBanner.value = "System Floating Rescue Button stopped"
        }
    }

    fun openOverlayPermissionSettings() {
        FloatingRescueService.openOverlayPermissionSettings(app)
    }

    fun toggleSystemHookSafety() {
        val nextEnabled = !systemHookSettings.value.hookEnabled
        vectorBridge.updateHookSettings { it.copy(hookEnabled = nextEnabled) }
        val msg = if (nextEnabled) {
            "CuM system gesture hook ENABLED"
        } else {
            "CuM system gesture hook DISABLED — stock gestures restored"
        }
        eventBus.emit(
            type = if (nextEnabled) CumEventType.GESTURE_STARTED else CumEventType.GESTURE_CANCELLED,
            source = "SafetyToggle",
            detail = msg
        )
        _statusBanner.value = msg
    }

    fun onSystemBridgeEventReceived(type: String, source: String, progress: Float, detail: String) {
        val parsedType = CumEventType.entries.firstOrNull { it.name == type } ?: CumEventType.GESTURE_PROGRESS
        eventBus.emit(
            type = parsedType,
            source = source,
            progress = progress,
            detail = detail
        )
    }

    fun onSystemUiHeartbeat(hooked: Boolean, detail: String) {
        vectorBridge.updateSystemUiHeartbeat(hooked, detail)
    }

    fun verifyVectorStatus(silent: Boolean = false) {
        val status = vectorBridge.runVerificationProbe()
        if (!silent) {
            eventBus.emit(
                type = CumEventType.APP_TRANSITION_FINISHED,
                source = "VectorProbe",
                detail = status.diagnosticSummary
            )
            _statusBanner.value = status.diagnosticSummary
        }
    }

    fun requestVectorScopes() {
        vectorBridge.requestMissingScopes { message ->
            _statusBanner.value = message
        }
    }

    fun testPrivilegedAction(action: SystemGestureAction) {
        val result = vectorBridge.executePrivilegedTest(action)
        result.onSuccess { msg ->
            _lastActionTestOutcome.value = true to msg
            eventBus.emit(
                type = CumEventType.GESTURE_FINISHED,
                source = "VectorVerifyAction",
                progress = 1f,
                detail = msg
            )
            _statusBanner.value = msg
        }.onFailure { err ->
            val msg = err.message ?: "Privileged action test failed"
            _lastActionTestOutcome.value = false to msg
            eventBus.emit(
                type = CumEventType.GESTURE_CANCELLED,
                source = "VectorVerifyAction",
                progress = 0f,
                detail = msg
            )
            _statusBanner.value = msg
        }
    }

    fun updateSystemHookSettings(transform: (SystemHookSettings) -> SystemHookSettings) {
        vectorBridge.updateHookSettings(transform)
    }

    suspend fun loadAppIcon(packageName: String, activityName: String): ImageBitmap? {
        return appsRepo.loadAppIcon(packageName, activityName)
    }

    fun launchShortcut(
        shortcut: PinnedShortcut,
        originPageName: String,
        anchorView: View?,
        sourceBounds: SourceBounds?
    ) {
        launchAppInternal(
            packageName = shortcut.packageName,
            activityName = shortcut.activityName,
            label = shortcut.label,
            originPageName = originPageName,
            anchorView = anchorView,
            sourceBounds = sourceBounds
        )
    }

    fun launchInstalledApp(
        app: InstalledAppInfo,
        originPageName: String,
        anchorView: View?,
        sourceBounds: SourceBounds?
    ) {
        launchAppInternal(
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label,
            originPageName = originPageName,
            anchorView = anchorView,
            sourceBounds = sourceBounds
        )
    }

    fun launchRecentSession(session: RecentTaskSession, anchorView: View?, bounds: SourceBounds?) {
        launchAppInternal(
            packageName = session.packageName,
            activityName = session.activityName,
            label = session.label,
            originPageName = "VerticalRecents",
            anchorView = anchorView,
            sourceBounds = bounds
        )
    }

    private fun launchAppInternal(
        packageName: String,
        activityName: String,
        label: String,
        originPageName: String,
        anchorView: View?,
        sourceBounds: SourceBounds?
    ) {
        eventBus.emit(
            type = CumEventType.APP_TRANSITION_STARTED,
            source = originPageName,
            packageName = packageName,
            bounds = sourceBounds,
            detail = "Launching $label"
        )
        val launched = appsRepo.launchApp(packageName, activityName, anchorView, sourceBounds)
        if (launched) {
            viewModelScope.launch {
                recentsRepo.recordLaunch(packageName, activityName, label, originPageName)
                eventBus.emit(
                    type = CumEventType.APP_TRANSITION_FINISHED,
                    source = originPageName,
                    packageName = packageName,
                    bounds = sourceBounds,
                    detail = "Dispatched $label"
                )
            }
        } else {
            _statusBanner.value = "Could not launch $label"
        }
    }

    fun openAppInfo(packageName: String) {
        appsRepo.openAppInfo(packageName)
    }

    fun addWorkspacePage(title: String) {
        viewModelScope.launch {
            launcherRepo.addPage(title)
            wallpaperRepo.ensurePagesCount(launcherRepo.state.value.pages.size)
        }
    }

    fun renameWorkspacePage(pageIndex: Int, title: String) {
        viewModelScope.launch { launcherRepo.renamePage(pageIndex, title) }
    }

    fun removeWorkspacePage(pageIndex: Int) {
        viewModelScope.launch {
            launcherRepo.removePage(pageIndex)
            wallpaperRepo.ensurePagesCount(launcherRepo.state.value.pages.size)
        }
    }

    fun pinAppToPage(pageIndex: Int, app: InstalledAppInfo) {
        viewModelScope.launch {
            launcherRepo.pinAppToPage(pageIndex, app)
            _statusBanner.value = "Pinned ${app.label} to page ${pageIndex + 1}"
        }
    }

    fun removeShortcutFromPage(pageIndex: Int, shortcutId: String) {
        viewModelScope.launch { launcherRepo.removeShortcutFromPage(pageIndex, shortcutId) }
    }

    fun pinAppToDock(app: InstalledAppInfo) {
        viewModelScope.launch {
            launcherRepo.pinAppToDock(app)
            _statusBanner.value = "Pinned ${app.label} to Dock"
        }
    }

    fun removeDockShortcut(shortcutId: String) {
        viewModelScope.launch { launcherRepo.removeDockShortcut(shortcutId) }
    }

    fun updateLauncherSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { launcherRepo.updateSettings(transform) }
    }

    fun resolveLocalWallpaperFile(fileName: String?): File? =
        wallpaperRepo.resolveLocalImageFile(fileName)

    fun setPageBuiltinWallpaper(pageIndex: Int, builtin: BuiltinWallpaper) {
        viewModelScope.launch { wallpaperRepo.setBuiltinWallpaper(pageIndex, builtin) }
    }

    fun importPagePhoto(pageIndex: Int, uri: Uri) {
        viewModelScope.launch {
            wallpaperRepo.importPhotoForPage(pageIndex, uri)
                .onSuccess { _statusBanner.value = "Updated wallpaper for Page ${pageIndex + 1}" }
                .onFailure { _statusBanner.value = "Failed to import photo: ${it.localizedMessage}" }
        }
    }

    fun updatePageFraming(
        pageIndex: Int,
        scale: Float? = null,
        offsetX: Float? = null,
        offsetY: Float? = null,
        parallaxFactor: Float? = null,
        scrimAlpha: Float? = null
    ) {
        viewModelScope.launch {
            wallpaperRepo.updatePageFraming(pageIndex, scale, offsetX, offsetY, parallaxFactor, scrimAlpha)
        }
    }

    fun setWallpaperBlendMode(mode: WallpaperBlendMode) {
        viewModelScope.launch { wallpaperRepo.setBlendMode(mode) }
    }

    fun setAmbientVignette(enabled: Boolean) {
        viewModelScope.launch { wallpaperRepo.setAmbientVignette(enabled) }
    }

    fun toggleRecentLock(sessionKey: String) {
        viewModelScope.launch { recentsRepo.toggleLock(sessionKey) }
    }

    fun dismissRecentSession(sessionKey: String) {
        viewModelScope.launch { recentsRepo.dismissSession(sessionKey) }
    }

    fun clearUnlockedRecents() {
        viewModelScope.launch { recentsRepo.clearUnlocked() }
    }

    fun updateGestureConfig(transform: (GestureLabConfig) -> GestureLabConfig) {
        viewModelScope.launch { gestureLabRepo.updateConfig(transform) }
    }

    fun exportUnifiedBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportUnifiedBundle(uri, gestureConfig.value)
                .onSuccess { _statusBanner.value = "Exported full CuM backup bundle" }
                .onFailure { _statusBanner.value = "Export failed: ${it.localizedMessage}" }
        }
    }

    fun exportLauncherOnly(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportLauncherOnly(uri)
                .onSuccess { _statusBanner.value = "Exported Launcher workspace JSON" }
                .onFailure { _statusBanner.value = "Export failed: ${it.localizedMessage}" }
        }
    }

    fun exportWallpaperOnly(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportWallpaperOnly(uri)
                .onSuccess { _statusBanner.value = "Exported Paged-Wallpaper JSON" }
                .onFailure { _statusBanner.value = "Export failed: ${it.localizedMessage}" }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.importFromUri(uri) { restoredGesture ->
                viewModelScope.launch { gestureLabRepo.updateConfig { restoredGesture } }
            }.onSuccess { msg ->
                wallpaperRepo.ensurePagesCount(launcherRepo.state.value.pages.size)
                _statusBanner.value = msg
            }.onFailure { err ->
                _statusBanner.value = "Import failed: ${err.localizedMessage}"
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }
}
