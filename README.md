# CuM — Control ur MultiVerse

CuM is an Android launcher and multi-page workspace application built with Kotlin and Jetpack Compose. It pairs an integrated per-page wallpaper renderer with a multi-page home screen, searchable app drawer, vertical recent-tasks deck, gesture/transition telemetry lab, and separated backup/restore.

## Implemented features

- **Multi-Page Workspace & App Drawer**: `HorizontalPager` home pages, customizable grid columns, floating glass dock, page manager (add/rename/remove pages), and searchable launcher drawer powered by real `PackageManager` app queries (`CATEGORY_HOME` + `CATEGORY_LAUNCHER`).
- **Integrated Paged-Wallpaper Studio**: Real-time parallax, crossfade, and depth-zoom wallpaper rendering driven directly by the workspace's continuous page scroll position. Supports curated built-in artwork or user-selected photos via the zero-permission Android Photo Picker, with per-page zoom, pan, parallax, and contrast scrim controls.
- **Vertical Recent Tasks Deck**: Vertically scrolling task-card stack for CuM-launched sessions with pin/lock protection, horizontal swipe-to-dismiss, and tap-to-resume.
- **Vector + libxposed API 102 Gesture Bridge & Lab**: CuM uses the modern `io.github.libxposed.api` module API and the companion `io.github.libxposed.service` bridge. Vector is the framework host; CuM targets its special `system` scope (system_server) and `com.android.systemui`, with activation probes, privileged action tests, live `RemotePreferences` tuning, and an in-app gesture sandbox.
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

Pinned source repositories for libxposed API 102, libxposed service, the official example module, Vector, XGesture, and EdgeX are under `references/`. Start at [`references/README.md`](references/README.md). Vector is the host framework; libxposed is the module API.

Initialize the two Git submodules with:

```bash
bash scripts/bootstrap-references.sh
```
