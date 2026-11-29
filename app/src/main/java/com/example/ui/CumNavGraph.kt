package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.events.CumEventType
import com.example.ui.components.InAppRescuePillOverlay
import com.example.ui.lab.GestureLabScreen
import com.example.ui.recents.VerticalRecentsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.CumTheme
import com.example.ui.wallpaper.WallpaperStudioScreen
import com.example.ui.workspace.WorkspaceScreen
import kotlinx.serialization.Serializable

@Serializable
object WorkspaceRoute

@Serializable
object WallpaperStudioRoute

@Serializable
object VerticalRecentsRoute

@Serializable
object GestureLabRoute

@Serializable
object SettingsRoute

@Composable
fun CumApp(viewModel: CumViewModel) {
    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val wallpaperState by viewModel.wallpaperState.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val recentSessions by viewModel.recentSessions.collectAsStateWithLifecycle()
    val gestureConfig by viewModel.gestureConfig.collectAsStateWithLifecycle()
    val systemHookSettings by viewModel.systemHookSettings.collectAsStateWithLifecycle()
    val vectorStatus by viewModel.vectorStatus.collectAsStateWithLifecycle()
    val hasOverlayPermission by viewModel.hasOverlayPermission.collectAsStateWithLifecycle()
    val isFloatingOverlayRunning by viewModel.isFloatingOverlayRunning.collectAsStateWithLifecycle()
    val pendingRoute by viewModel.pendingRoute.collectAsStateWithLifecycle()
    val lastActionTestOutcome by viewModel.lastActionTestOutcome.collectAsStateWithLifecycle()
    val eventHistory by viewModel.eventHistory.collectAsStateWithLifecycle()
    val isDefaultHome by viewModel.isDefaultHome.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isInitializing by viewModel.isInitializing.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val rootView = LocalView.current

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(pendingRoute, isInitializing) {
        if (!isInitializing && pendingRoute != null) {
            when (pendingRoute) {
                "recents" -> navController.navigate(VerticalRecentsRoute) { launchSingleTop = true }
                "gesture_lab" -> navController.navigate(GestureLabRoute) { launchSingleTop = true }
                "home" -> navController.popBackStack(WorkspaceRoute, inclusive = false)
            }
            viewModel.consumePendingRoute()
        }
    }

    LaunchedEffect(viewModel.eventBus) {
        viewModel.eventBus.events.collect { event ->
            if (event.type == CumEventType.HOME_REQUESTED) {
                navController.popBackStack(WorkspaceRoute, inclusive = false)
            } else if (event.type == CumEventType.RECENTS_REQUESTED && event.source == "VectorHook") {
                navController.navigate(VerticalRecentsRoute) {
                    launchSingleTop = true
                }
            }
        }
    }

    CumTheme(useDynamicColor = workspaceState.settings.useDynamicColor) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isInitializing) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                NavHost(
                    navController = navController,
                    startDestination = WorkspaceRoute,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<WorkspaceRoute> {
                        WorkspaceScreen(
                            workspaceState = workspaceState,
                            wallpaperState = wallpaperState,
                            installedApps = installedApps,
                            gestureConfig = gestureConfig,
                            latestEvent = eventHistory.firstOrNull(),
                            eventBus = viewModel.eventBus,
                            resolveLocalWallpaper = viewModel::resolveLocalWallpaperFile,
                            loadAppIcon = viewModel::loadAppIcon,
                            onLaunchShortcut = { shortcut, pageName, bounds ->
                                viewModel.launchShortcut(shortcut, pageName, rootView, bounds)
                            },
                            onLaunchInstalledApp = { app, pageName, bounds ->
                                viewModel.launchInstalledApp(app, pageName, rootView, bounds)
                            },
                            onOpenAppInfo = viewModel::openAppInfo,
                            onPinToPage = viewModel::pinAppToPage,
                            onRemoveFromPage = viewModel::removeShortcutFromPage,
                            onPinToDock = viewModel::pinAppToDock,
                            onRemoveFromDock = viewModel::removeDockShortcut,
                            onAddPage = viewModel::addWorkspacePage,
                            onRenamePage = viewModel::renameWorkspacePage,
                            onRemovePage = viewModel::removeWorkspacePage,
                            onOpenWallpapers = { navController.navigate(WallpaperStudioRoute) },
                            onOpenRecents = { navController.navigate(VerticalRecentsRoute) },
                            onOpenGestureLab = { navController.navigate(GestureLabRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) }
                        )
                    }

                    composable<WallpaperStudioRoute> {
                        WallpaperStudioScreen(
                            pages = workspaceState.pages,
                            wallpaperState = wallpaperState,
                            resolveLocalFile = viewModel::resolveLocalWallpaperFile,
                            onSelectBuiltin = viewModel::setPageBuiltinWallpaper,
                            onPickPhoto = viewModel::importPagePhoto,
                            onUpdateFraming = viewModel::updatePageFraming,
                            onSetBlendMode = viewModel::setWallpaperBlendMode,
                            onSetAmbientVignette = viewModel::setAmbientVignette,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<VerticalRecentsRoute> {
                        VerticalRecentsScreen(
                            sessions = recentSessions,
                            installedApps = installedApps,
                            loadAppIcon = viewModel::loadAppIcon,
                            onResumeSession = { session, bounds ->
                                viewModel.launchRecentSession(session, rootView, bounds)
                            },
                            onLaunchInstalledApp = { app, bounds ->
                                viewModel.launchInstalledApp(app, "QuickSwitch", rootView, bounds)
                            },
                            onToggleLock = viewModel::toggleRecentLock,
                            onDismissSession = viewModel::dismissRecentSession,
                            onClearUnlocked = viewModel::clearUnlockedRecents,
                            onOpenAppInfo = viewModel::openAppInfo,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<GestureLabRoute> {
                        GestureLabScreen(
                            config = gestureConfig,
                            systemHookSettings = systemHookSettings,
                            vectorStatus = vectorStatus,
                            hasOverlayPermission = hasOverlayPermission,
                            isFloatingOverlayRunning = isFloatingOverlayRunning,
                            lastActionTestOutcome = lastActionTestOutcome,
                            eventHistory = eventHistory,
                            isDefaultHome = isDefaultHome,
                            eventBus = viewModel.eventBus,
                            onUpdateConfig = viewModel::updateGestureConfig,
                            onUpdateSystemHookSettings = viewModel::updateSystemHookSettings,
                            onSetFloatingOverlayEnabled = viewModel::setFloatingOverlayEnabled,
                            onOpenOverlayPermissionSettings = viewModel::openOverlayPermissionSettings,
                            onToggleHookSafety = viewModel::toggleSystemHookSafety,
                            onVerifyVector = { viewModel.verifyVectorStatus(silent = false) },
                            onRequestScopes = viewModel::requestVectorScopes,
                            onTestPrivilegedAction = viewModel::testPrivilegedAction,
                            onOpenHomeSettings = viewModel::openDefaultHomeSettings,
                            onTriggerHome = {
                                navController.popBackStack(WorkspaceRoute, inclusive = false)
                            },
                            onTriggerRecents = {
                                navController.navigate(VerticalRecentsRoute)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            settings = workspaceState.settings,
                            onUpdateSettings = viewModel::updateLauncherSettings,
                            onExportUnified = viewModel::exportUnifiedBackup,
                            onExportLauncherOnly = viewModel::exportLauncherOnly,
                            onExportWallpaperOnly = viewModel::exportWallpaperOnly,
                            onImportBackup = viewModel::importBackup,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }

            if (!isInitializing && gestureConfig.inAppRescuePillEnabled && !isFloatingOverlayRunning) {
                InAppRescuePillOverlay(
                    hookSettings = systemHookSettings,
                    vectorStatus = vectorStatus,
                    installedApps = installedApps,
                    hasOverlayPermission = hasOverlayPermission,
                    loadAppIcon = viewModel::loadAppIcon,
                    onToggleHook = viewModel::toggleSystemHookSafety,
                    onSwapToApp = { app ->
                        viewModel.launchInstalledApp(app, "InAppRescue", rootView, null)
                    },
                    onOpenRecents = {
                        navController.navigate(VerticalRecentsRoute) { launchSingleTop = true }
                    },
                    onGoHome = {
                        navController.popBackStack(WorkspaceRoute, inclusive = false)
                    },
                    onOpenGestureLab = {
                        navController.navigate(GestureLabRoute) { launchSingleTop = true }
                    },
                    onEnableSystemOverlay = {
                        viewModel.setFloatingOverlayEnabled(true)
                    },
                    onTestAction = viewModel::testPrivilegedAction
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            )
        }
    }
}
