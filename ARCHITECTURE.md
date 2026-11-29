# Architecture

> Describes what is actually present in this repository. See `docs/PROJECT_DESIGN.md` for intended product behavior, confirmed design decisions, and open feasibility questions.

## Overview

CuM (`com.aistudio.cumlauncher.vkmqrx`) includes an Android application module (`:app`) built with Kotlin, Jetpack Compose, Material 3, modern `libxposed` module API `102.0.0` plus companion service API `102.0.0`, and Gradle Kotlin DSL (`AGP 9.1.1`, `compileSdk = 37`, `minSdk = 26`). It implements the in-process MultiVerse Launcher workspace, integrated continuous Paged-Wallpaper renderer, versioned gesture/transition event bus, custom Vertical Recent Tasks deck, isolated backup/restore flows, and a system-gesture module using modern libxposed API 102, hosted by Vector, scoped to `system` + `com.android.systemui`.

## Repository map

```text
.
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── resources/META-INF/xposed/
│       │   │   ├── java_init.list      # com.example.xposed.CumXposedModule
│       │   │   ├── module.prop         # minApiVersion=102, targetApiVersion=102
│       │   │   └── scope.list          # system, com.android.systemui, app package
│       │   ├── java/com/example/
│       │   │   ├── CumApplication.kt
│       │   │   ├── MainActivity.kt
│       │   │   ├── core/
│       │   │   │   ├── apps/InstalledAppsRepository.kt
│       │   │   │   ├── backup/CumBackupManager.kt
│       │   │   │   ├── bridge/
│       │   │   │   │   ├── VectorBridgeClient.kt
│       │   │   │   │   ├── VectorBridgeContract.kt
│       │   │   │   │   └── VectorSelfHookProbe.kt
│       │   │   │   ├── events/
│       │   │   │   │   ├── CumEventContract.kt
│       │   │   │   │   └── GestureLabRepository.kt
│       │   │   │   ├── launcher/
│       │   │   │   │   ├── LauncherModels.kt
│       │   │   │   │   └── LauncherWorkspaceRepository.kt
│       │   │   │   ├── recents/RecentTasksRepository.kt
│       │   │   │   └── wallpaper/
│       │   │   │       ├── PagedWallpaperModels.kt
│       │   │   │       └── PagedWallpaperRepository.kt
│       │   │   ├── xposed/
│       │   │   │   └── CumXposedModule.kt
│       │   │   ├── overlay/
│       │   │   │   └── FloatingRescueService.kt
│       │   │   └── ui/
│       │   │       ├── CumNavGraph.kt
│       │   │       ├── CumViewModel.kt
│       │   │       ├── components/
│       │   │       │   ├── AppIconView.kt
│       │   │       │   └── InAppRescuePill.kt
│       │   │       ├── lab/GestureLabScreen.kt
│       │   │       ├── recents/VerticalRecentsScreen.kt
│       │   │       ├── settings/SettingsScreen.kt
│       │   │       ├── theme/{Color,Theme,Type}.kt
│       │   │       ├── wallpaper/{PagedWallpaperCanvas,WallpaperStudioScreen}.kt
│       │   │       └── workspace/WorkspaceScreen.kt
│       │   └── res/
│       │       ├── drawable/           # Launcher foreground/background + built-in page wallpapers
│       │       ├── font/               # Space Grotesk, Plus Jakarta Sans, JetBrains Mono
│       │       ├── mipmap-*/           # Adaptive and legacy launcher icons
│       │       └── values/             # strings.xml, themes.xml
│       └── test/java/com/example/
│           └── CumCoreModelsTest.kt
├── docs/
│   ├── PROJECT_DESIGN.md
│   ├── PROJECT_SETUP.md
│   ├── RELEASE_SIGNING.md
│   ├── RELEASE_WORKFLOW.md
│   └── VECTOR_DEVICE_VALIDATION.md
├── gradle/libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── metadata.json
├── references/
│   ├── README.md                  # pinned source reference map
│   ├── libxposed-api/              # modern module API source
│   ├── libxposed-service/          # framework service API source
│   ├── libxposed-example/          # official API 102 example module
│   ├── libxposed-helper/           # optional API 100 helper, not the target API
│   └── Vector/
│       ├── README.md              # Vector framework host notes
│       └── framework/              # pinned Vector framework source
├── scripts/bootstrap-references.sh
├── scripts/collect-vector-diagnostics.sh
├── .github/workflows/
│   ├── android-build.yml
│   └── cleanup-releases.yml
├── .gitmodules
├── AGENTS.md
├── ARCHITECTURE.md
└── README.md
```

## Implemented components

- **`CumApplication`, `MainActivity`, & `CumNavGraph`**: Initializes the Direct-Boot-safe `VectorBridgeClient` and `CumEventBus`, declares `CATEGORY_LAUNCHER` / `CATEGORY_HOME` and `ACTION_OPEN_CUM_RECENTS`, registers the bridge `BroadcastReceiver` for system-hook telemetry and SystemUI heartbeats, and refreshes installed apps / Vector probe status on `onResume`.
- **`core/bridge/*` (`VectorBridgeClient`, `VectorBridgeContract`, `VectorSelfHookProbe`)**: Binds to the framework through the libxposed service API (`XposedServiceHelper`); defers credential-protected local preferences until the user is unlocked (the service provider may start before first unlock); syncs `SystemHookSettings` to `system_server` and SystemUI via `RemotePreferences` (with local fallback and retry-on-unavailable readiness probes), enforces per-boot manual arming via `Settings.Global.BOOT_COUNT` and boot wall-time guards (`isSessionArmedForBoot`, defaulting `hookEnabled = false` on startup/reboot), probes ART self-hook injection, pings `SystemUI` on demand, and uses synchronous `PackageManager.checkPermission` tokens only for the app/system_server probes and one-tap privileged action tests; SystemUI status comes from a separate process heartbeat (`Test Back`, `Test Home`, `Test Recents`).
- **`xposed/CumXposedModule`**: Implements `io.github.libxposed.api.XposedModule` (API `102`):
  - In `system` (`system_server`): hooks `PermissionManagerServiceImpl`/`PermissionManagerService`/`PackageManagerService.checkPermission` for verification probes and privileged `InputManager.injectInputEvent` / `ACTION_OPEN_CUM_RECENTS` execution, hooks `PointerEventDispatcher.onInputEvent` for global left/right/bottom zone gesture recognition, and conditionally suppresses `InputMonitor`/`InputManagerService.pilferPointers()` while a CuM gesture zone is active — all failing closed (`hookEnabled = false`) on every reboot until manually re-armed in the current boot.
  - In `com.android.systemui`: hooks `EdgeBackGestureHandler` (`isWithinTouchRegion`, `isWithinInsets`, `onMotionEvent`, `onInputEvent`) to suppress native edge-back gestures only when armed in the current boot, and registers an exported receiver to reply to `ACTION_PING_SYSTEMUI` with a live `ACTION_SYSTEMUI_HEARTBEAT`.
  - In CuM's own package: hooks `VectorSelfHookProbe.isModuleHooked()` to verify module classloading/hooking in the app process.
- **`InstalledAppsRepository`**: Queries launchable apps via `PackageManager` using a targeted `<queries>` manifest declaration (no `QUERY_ALL_PACKAGES`), caches app icons, dispatches launches with `ActivityOptions.makeClipRevealAnimation` when source bounds are available, and opens System Home App Settings.
- **`LauncherWorkspaceRepository`**: Manages multi-page workspace layout, dock shortcuts, and launcher grid settings in `filesDir/launcher_workspace.json`. Seeds initial pages from installed device apps on first launch.
- **`PagedWallpaperRepository` & `PagedWallpaperCanvas`**: Strictly separated from Launcher persistence (`filesDir/paged_wallpaper.json` and `filesDir/wallpapers/`). Renders per-page built-in or user-picked (`ActivityResultContracts.PickVisualMedia`) wallpapers directly behind the workspace `HorizontalPager`, driven by real `currentPage + currentPageOffsetFraction` scroll progress.
- **`RecentTasksRepository` & `VerticalRecentsScreen`**: Tracks CuM-launched app sessions in `filesDir/recent_tasks.json` and presents them in a vertical card deck with lock/pin protection, horizontal swipe-to-dismiss, and tap-to-resume.
- **`CumEventBus`, `GestureLabRepository`, & `GestureLabScreen`**: Combines libxposed/Vector status verification cards, clickable privileged test actions (`Test Back`, `Test Home`, `Test Recents`), live `RemotePreferences` gesture/suppression toggles, floating rescue overlay controls, in-app gesture sandbox, and live event stream logs.
- **`overlay/FloatingRescueService` & `InAppRescuePillOverlay`**: Draggable system-wide `TYPE_APPLICATION_OVERLAY` (`specialUse` foreground service with `SYSTEM_ALERT_WINDOW`) + in-app Compose fallback pill providing an emergency one-tap system-hook kill-switch (`Disable System Hook`), fallback Back/Home/Recents actions, and a quick installed/recent app swapper strip. System overlay auto-start is also gated to the current boot session.
- **`CumBackupManager` & `SettingsScreen`**: Exports/imports Launcher-only JSON, Wallpaper-only JSON, or a unified CuM JSON bundle via Storage Access Framework (`CreateDocument` / `OpenDocument`), and displays `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE`.

## Persistence boundaries

- Launcher workspace state (`launcher_workspace.json`), Paged-Wallpaper state (`paged_wallpaper.json` + `wallpapers/`), recent task sessions (`recent_tasks.json`), Gesture Lab preferences (`cum_gesture_lab` DataStore), and libxposed bridge settings (`RemotePreferences` / `cum_vector_bridge_local`) are stored independently.
- Unified backup bundles compose separate `launcherWorkspace` and `pagedWallpaper` payloads rather than merging their schemas.

## Current limitations

- `VerticalRecentsScreen` manages CuM-launched task sessions rather than Android's system-wide Quickstep task snapshots.
- System-side hooks (`CumXposedModule`) require activation in Vector Manager with scopes `system`, `com.android.systemui`, and `com.aistudio.cumlauncher.vkmqrx` plus a device reboot, and have not yet been runtime-verified on the physical OnePlus Ace 6T / DerpFest Android 17 target. Follow `docs/VECTOR_DEVICE_VALIDATION.md`; CI compilation is not proof of system-process injection.
