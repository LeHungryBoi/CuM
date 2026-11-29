# CuM — Control ur MultiVerse

CuM is an Android launcher and multi-page workspace application built with Kotlin and Jetpack Compose. It pairs an integrated per-page wallpaper renderer with a multi-page home screen, searchable app drawer, vertical recent-tasks deck, gesture/transition telemetry lab, and separated backup/restore.

## Implemented features

- **Multi-Page Workspace & App Drawer**: `HorizontalPager` home pages, customizable grid columns, floating glass dock, page manager (add/rename/remove pages), and searchable launcher drawer powered by real `PackageManager` app queries (`CATEGORY_HOME` + `CATEGORY_LAUNCHER`).
- **Integrated Paged-Wallpaper Studio**: Real-time parallax, crossfade, and depth-zoom wallpaper rendering driven directly by the workspace's continuous page scroll position. Supports curated built-in artwork or user-selected photos via the zero-permission Android Photo Picker, with per-page zoom, pan, parallax, and contrast scrim controls.
- **Vertical Recent Tasks Deck**: Vertically scrolling task-card stack for CuM-launched sessions with pin/lock protection, horizontal swipe-to-dismiss, and tap-to-resume.
- **Vector / LibXposed Gesture Bridge & Lab**: Includes a `libxposed` API 102 module targeting `android` (`system_server`) and `com.android.systemui` (`EdgeBackGestureHandler` + `PointerEventDispatcher` + `pilferPointers` suppression), synchronous activation probes, one-tap privileged action verification (`Test Back` / `Test Home` / `Test Recents`), live `RemotePreferences` edge tuning, and an in-app gesture sandbox.
- **Isolated & Unified Backup**: Export or import Launcher workspace JSON, Paged-Wallpaper JSON, or a unified CuM bundle via Android Storage Access Framework.

## Documentation

- **[Project design](docs/PROJECT_DESIGN.md):** product direction, confirmed decisions, architecture proposals, reference repositories, open questions, and milestones.
- **[Architecture](ARCHITECTURE.md):** implemented modules, data flow, and persistence boundaries.
- **[Agent instructions](AGENTS.md):** engineering conventions and documentation rules.
- **[Vector device validation](docs/VECTOR_DEVICE_VALIDATION.md):** a device-side acceptance checklist for binder, app, system_server, and SystemUI hooks.
- **[Release workflow](docs/RELEASE_WORKFLOW.md)** and **[Release signing](docs/RELEASE_SIGNING.md)**

## Build

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

## Reference sources

EdgeX and XGesture remain read-only research Git submodules under `references/`. The Vector framework and libxposed documentation index is maintained at [`references/Vector/README.md`](references/Vector/README.md); it is a tracked document, not a clone of Vector's large native source tree.

Initialize the two Git submodules with:

```bash
bash scripts/bootstrap-references.sh
```
