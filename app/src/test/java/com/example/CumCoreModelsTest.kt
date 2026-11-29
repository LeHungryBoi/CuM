package com.example

import com.example.core.apps.InstalledAppInfo
import com.example.core.backup.CumUnifiedBackupBundle
import com.example.core.bridge.SystemGestureAction
import com.example.core.bridge.SystemHookSettings
import com.example.core.bridge.VectorBridgeContract
import com.example.core.events.CumEventBus
import com.example.core.events.CumEventType
import com.example.core.events.GestureLabConfig
import com.example.core.launcher.LauncherWorkspaceState
import com.example.core.wallpaper.BuiltinWallpaper
import com.example.core.wallpaper.PagedWallpaperState
import com.example.core.wallpaper.WallpaperBlendMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CumCoreModelsTest {

    @Test
    fun `workspace seeding creates 3 pages and dock from installed apps`() {
        val sampleApps = (1..20).map { idx ->
            InstalledAppInfo(
                packageName = "com.sample.app$idx",
                activityName = "com.sample.app$idx.MainActivity",
                label = "App $idx",
                isSystemApp = false
            )
        }

        val workspace = LauncherWorkspaceState.seededFromInstalledApps(sampleApps)

        assertEquals(3, workspace.pages.size)
        assertEquals(4, workspace.dockShortcuts.size)
        assertEquals(12, workspace.pages[0].shortcuts.size)
        assertEquals(4, workspace.pages[1].shortcuts.size)
        assertEquals(0, workspace.pages[2].shortcuts.size)
    }

    @Test
    fun `paged wallpaper state returns fallback config for extra pages`() {
        val state = PagedWallpaperState()
        val page4 = state.configForPage(3)
        assertEquals(3, page4.pageIndex)
        assertEquals(BuiltinWallpaper.NEBULA, page4.builtin)
    }

    @Test
    fun `event bus records ordered events with versioned contract`() {
        val bus = CumEventBus()
        bus.emit(CumEventType.GESTURE_STARTED, source = "Test", progress = 0f)
        bus.emit(CumEventType.GESTURE_FINISHED, source = "Test", progress = 0.85f)

        val history = bus.history.value
        assertEquals(2, history.size)
        assertEquals(CumEventType.GESTURE_FINISHED, history.first().type)
        assertEquals(0.85f, history.first().progress)
        assertTrue(history.first().id > history.last().id)
    }

    @Test
    fun `unified backup bundle keeps launcher and wallpaper schemas separated`() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val bundle = CumUnifiedBackupBundle(
            launcherWorkspace = LauncherWorkspaceState(),
            pagedWallpaper = PagedWallpaperState(blendMode = WallpaperBlendMode.CROSSFADE_BLEND),
            gestureLab = GestureLabConfig(edgeZoneWidthDp = 32f)
        )

        val encoded = json.encodeToString(bundle)
        val decoded = json.decodeFromString<CumUnifiedBackupBundle>(encoded)

        assertEquals(WallpaperBlendMode.CROSSFADE_BLEND, decoded.pagedWallpaper.blendMode)
        assertEquals(32f, decoded.gestureLab?.edgeZoneWidthDp)
        assertTrue(encoded.contains("\"launcherWorkspace\""))
        assertTrue(encoded.contains("\"pagedWallpaper\""))
    }

    @Test
    fun `vector bridge defaults enable native edge suppression and round-trip cleanly`() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val settings = SystemHookSettings(
            hookEnabled = true,
            disableNativeEdgeBack = true,
            disableNativeBottomNav = true,
            leftEdgeAction = SystemGestureAction.SYSTEM_BACK,
            rightEdgeAction = SystemGestureAction.SYSTEM_HOME,
            bottomEdgeAction = SystemGestureAction.CUM_VERTICAL_RECENTS
        )

        val encoded = json.encodeToString(settings)
        val decoded = json.decodeFromString<SystemHookSettings>(encoded)

        assertEquals(settings, decoded)
        assertTrue(VectorBridgeContract.PROBE_SYSTEM_SERVER.startsWith(VectorBridgeContract.APP_PACKAGE))
        assertTrue(VectorBridgeContract.EXEC_SYSTEM_BACK.startsWith(VectorBridgeContract.APP_PACKAGE))
    }
}
