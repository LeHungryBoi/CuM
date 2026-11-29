# CuM — Control ur MultiVerse

> Central product and technical design document. This records the intended product, confirmed decisions, current architectural direction, and unresolved questions. It is not a changelog and must not be treated as a description of implemented code.

## 1. Purpose and status

CuM (Control ur MultiVerse) is an Android launcher and system-interaction project exploring a more controllable home-screen experience: a multi-page workspace with integrated wallpaper rendering, custom app transitions, gesture-driven navigation, and a user-defined Recent Tasks experience.

The repository now includes a Jetpack Compose Android application (`:app`) implementing the multi-page workspace, integrated continuous paged-wallpaper renderer, in-process gesture/transition event bus, vertical recent-tasks session deck, isolated backup/restore flows, and a Vector-hosted modern libxposed API 102 module (`CumXposedModule`) targeting the special `system` scope (system_server) and `com.android.systemui` with synchronous verification probes. On-device ROM validation for input suppression, custom gesture routing, and privileged OS task-surface integration remains open.

### Decision labels

- **LOCKED** — explicitly chosen and should be treated as a project constraint.
- **DIRECTION** — the preferred approach, but implementation details or feasibility still need validation.
- **OPEN** — unresolved; investigate before choosing.
- **DEFERRED** — intentionally not on the current critical path.
- **REJECTED** — do not build around this approach.

## 2. Confirmed decisions and constraints

| Status | Decision | Consequence |
|---|---|---|
| LOCKED | Project name: **CuM — Control ur MultiVerse**. | Use CuM in project-facing documentation and naming. |
| LOCKED | **Do not depend on QuickSwitch.** It is no longer a viable maintained integration path, and its manager app is not open source. | Do not make QuickSwitch a dependency, setup requirement, or assumed Recents provider. |
| LOCKED | Keep the official libxposed API, libxposed service, official API-102 example, Vector framework, XGesture, and EdgeX source trees as pinned Git submodules under `references/`. | Pin upstream commits; initialize direct references during agent setup; treat checkouts as read-only and adapt reusable code in CuM's source tree. |
| LOCKED | Maintain this central design document. | Agents must update it when a feature's final form or a project decision is explicitly confirmed. |
| LOCKED | CuM targets the modern **libxposed API 102** and its companion libxposed service API. Vector is the framework host/runtime, not a separate module-development API. | Use `io.github.libxposed.api.XposedModule`, `io.github.libxposed.service`, `minApiVersion=102`, and `targetApiVersion=102`. Do not use legacy `de.robv.android.xposed` APIs. Use the special `system` scope for system_server. Physical verification on the target ROM is still required. |
| DIRECTION | Prefer root/LSPosed-level input interception research over ROM-specific SystemUI patches. | Study system input hooks and a small system bridge; validate on the target ROM before committing to the design. |
| DIRECTION | Keep Paged-Wallpaper's settings and data separate from Launcher settings and data. | Treat it as an isolated feature/module with its own persistence and backup boundary. |
| DIRECTION | The Launcher should own workspace page position and wallpaper rendering if the integrated design is adopted. | Prefer rendering from actual workspace state over guessing static-wallpaper crop/scroll behavior or relying on a separate Live Wallpaper surface. |
| OPEN | Decide whether to fork an existing open-source Launcher or build the Launcher shell from a smaller base. | Evaluate Android 17 compatibility, import/export, maintainability, Quickstep/Recents integration, and license. |
| OPEN | Determine whether root hooks can reliably intercept the desired gestures and coordinate a custom navigation/Recents experience on the target ROM. | Build a minimal feasibility prototype before committing to a full implementation. |
| OPEN | Determine how CuM can enumerate, launch, dismiss, and animate actual recent tasks. | A custom overlay is not automatically a replacement for Android's real task/Recents machinery. |
| DEFERRED | Static-image "Lite mode" using WallpaperManager. | Do not make this the primary architecture: Launcher-dependent crop and scroll behavior is too variable for exact page alignment. Revisit only as an optional export/fallback. |

## 3. Product direction

### 3.1 Launcher and workspace

The long-term experience is Launcher-centered. The workspace should know its own page count, current page, scroll position, icon bounds, and animation progress. This removes the need to infer those values from a third-party Launcher through the static/dynamic wallpaper APIs.

The actual Launcher baseline is not selected yet. A candidate must be evaluated for:

- Active development and a maintainable upstream.
- Reliable import/export or backup/restore of workspace layout and settings.
- Android 17 and target-ROM compatibility.
- A practical path to own or coordinate Home, Back, and Recents gestures.
- A codebase that can be forked without creating an unreasonable permanent merge burden.

Do not choose a Launcher solely because its screenshots or customization options look attractive.

### 3.2 Integrated multi-page wallpaper

Paged-Wallpaper should remain a distinct feature area, not be merged into the Launcher's generic settings or data model.

Preferred direction:

- The Launcher owns the workspace viewport and the actual page-scroll progress.
- The wallpaper feature owns page images, per-page framing/crop/zoom/parallax settings, composition, and rendering.
- The renderer receives the Launcher's real page position and renders the corresponding content directly in the workspace.
- Wallpaper settings and assets have an independent persistence/backup boundary from Launcher layout settings.

This is a target architecture, not an implementation claim. The exact module boundary and renderer technology remain open.

### 3.3 Gesture and system bridge

The current preferred investigation path is a small root/LSPosed integration that observes or intercepts the relevant system input, then communicates with the CuM application process.

EdgeX is a legacy-API reference for Android system-process hook targets and input interception algorithms. XGesture is the direct modern libxposed API 102 reference for input-filter interception, gesture session ownership, overlay UI, and task-switcher-style panels.

Do not assume that either reference directly provides CuM's full requirements. In particular:

- Intercepting an edge gesture is not the same as owning Android's complete navigation gesture pipeline.
- Triggering Home or Recents is not the same as controlling the App Window transition.
- A root-created or application overlay is not automatically equivalent to the system Recents surface.
- Hook points, input cancellation, task access, transition callbacks, and window layers can differ across Android versions and ROMs.

Keep system hooks narrow. Put product behavior, animation policy, and UI in CuM's own process wherever possible. The system-side component should publish a small, versioned event contract rather than becoming the home for all product logic.

### 3.4 Event and transition model

The design may need events for:

- Gesture start, progress, completion, and cancellation.
- Home and Recents requests.
- App launch and close transition lifecycle.
- Source icon bounds and destination bounds, when the system/Launcher can provide them.
- Task identity and display identity, when reliably available.

Candidate event names include `GESTURE_STARTED`, `GESTURE_PROGRESS`, `GESTURE_FINISHED`, `GESTURE_CANCELLED`, `HOME_REQUESTED`, `RECENTS_REQUESTED`, `APP_TRANSITION_STARTED`, and `APP_TRANSITION_FINISHED`.

These are illustrative names, not a frozen IPC schema. Decide the transport only after measuring event frequency and lifecycle requirements. High-frequency progress updates should not be sent as a stream of ordinary broadcasts; investigate Binder/AIDL or another suitable low-latency channel. Low-frequency commands and notifications can use simpler IPC.

### 3.5 Custom Recent Tasks experience

A custom Recent Tasks interface is a major area of interest. The desired visual direction includes the older vertically scrolling task-card arrangement, rather than the common horizontal overview layout.

Keep two problems separate:

1. Drawing and animating CuM's own Recent UI.
2. Reliably accessing and controlling Android's actual recent tasks and app windows.

The first is normal application UI work. The second may require privileged/hidden system APIs or system-process integration and must be proven separately. Do not claim that an overlay alone replaces Quickstep or Android Recents.

## 4. Reference repositories

These are pinned source references, not Gradle dependencies or runtime components. Read and reuse their source directly when it already implements the requested behavior; adapt only CuM's integration boundary.

### 4.1 EdgeX

- Repository: https://github.com/fcmfcm1999/EdgeX
- Local path: `references/EdgeX/`
- Pinned upstream commit: `a48ec9b15fdcda75bb9c34e218eaaa69bcb42a31`
- License: GPL-3.0
- Primary use: legacy Xposed implementation reference for Android system-process hook targets, input-filter behavior, hardware-key handling, action dispatch, and system-side overlay examples. The `android` process name is not the modern libxposed `system` scope name.
- Compatibility note: its README currently identifies Pixel 9 / Android 16 and an Android 16 emulator as verified environments. That is not evidence of compatibility with CuM's target device/ROM.

Use EdgeX to understand Android framework targets and established input-filter techniques, but implement all CuM module hooks with modern libxposed API 102. Use XGesture for the modern API-102 system input-filter call path.

### 4.2 XGesture

- Repository: https://github.com/qpst4/XGesture
- Local path: `references/XGesture/`
- Pinned upstream commit: `d5781e60b5c53982e34cf4469021f170e8148fb7`
- License: AGPL-3.0
- Primary use: Android gesture pipelines, Accessibility-based detection, Root/Shizuku/KernelSU/Magisk and optional LSPosed integration, overlay/panel UI, and task-switcher-style interaction patterns.
- Compatibility note: its README describes Android 12+ support and a multi-privilege architecture. This does not mean it replaces the native Quickstep/Recents provider.

Study XGesture for application-side gesture processing, overlay lifecycle, panel interaction, and UI organization. Do not assume its task-switcher feature is a full replacement for system Recents.

### 4.3 libxposed API, service, and official example

- Official module API repository: https://github.com/libxposed/api
- Local source: `references/libxposed-api/`
- Pinned commit: `39cac0845771547c9c67a3e3ce255af110a54a0e` (the same API gitlink used by the pinned Vector framework source)
- Public API reference: https://libxposed.github.io/api/
- Primary source files: `XposedModule.java`, `XposedModuleInterface.java`, `XposedInterface.java`, and `package-info.java`

CuM uses the modern libxposed module API, not a Vector-specific API. API 102 adds hot reload and atomic hook replacement; it also forbids modules targeting API 102 or higher from calling legacy `de.robv.android.xposed` APIs. Do not set `autoHotReload=true` until CuM implements and tests both hot-reload callbacks and safely releases/replaces old hook handles.

### 4.4 libxposed service API

- Official service repository: https://github.com/libxposed/service
- Local source: `references/libxposed-service/`
- Pinned commit: `3318940876192e29cf6ab07637e899e22a87ebf0` (the service gitlink used by the pinned Vector framework source)
- Public service Javadoc: https://libxposed.github.io/service/
- Primary source files: `XposedService.java`, `XposedServiceHelper.java`, `RemotePreferences.java`, and `XposedProvider.java`

The service API handles app-to-framework communication: service binding, dynamic scope requests, framework identity/capabilities, RemotePreferences, remote files, and API-102 hot-reload requests. Its provider is Direct-Boot aware; keep app initialization safe before first unlock.

### 4.5 Official API-102 example module

- Official example: https://github.com/libxposed/example
- Local source: `references/libxposed-example/`
- Pinned commit: `b94ee7e5f53d7039d38446b61605d6fa2a393c8f`
- Inspect `ModuleMainKt.kt`, `ModuleMain.java`, `META-INF/xposed/module.prop`, `java_init.list`, `scope.list`, `proguard-rules.pro`, and `gradle/libs.versions.toml`.

Use this as the standard module skeleton and API-102 coding example. It demonstrates lifecycle callbacks, interceptor chains, invokers, service APIs, metadata, ProGuard rules, and API-102 hot-reload lifecycle.

### 4.6 Vector framework host

- Official framework repository: https://github.com/JingMatrix/Vector
- Local source: `references/Vector/framework/`
- Pinned framework commit: `6f6b976e3315c158d501f743c3c609e80cae7ec8`
- Framework notes: `references/Vector/README.md`

Vector is the framework host/runtime. Its root `.gitmodules` contains separate gitlinks for the libxposed module API and service API; at the pinned Vector commit those are exactly the API and service commits listed above. Use Vector source/releases to verify host compatibility and framework behavior, not as a substitute for the libxposed API contract. CuM intentionally does not initialize Vector's nested native dependencies.



### 4.7 Reference-source rules

- Keep reference repositories pinned as Git submodules; they are source material, not Gradle dependencies.
- Initialize only CuM's direct reference submodules with `bash scripts/bootstrap-references.sh`. Do not recursively fetch Vector's nested native dependencies.
- Do not edit files inside a reference submodule. Adapt reusable code in CuM's own source tree.
- Do not run `git submodule update --remote` automatically. Review and update pins deliberately.
- When citing a reference, identify the repository, pinned commit, and exact source file/path.
- A pin provides reproducibility; it does not prove runtime compatibility with the target ROM.

Initialize the references after cloning:

```bash
git clone https://github.com/LeHungryBoi/CuM.git
cd CuM
bash scripts/bootstrap-references.sh
```

Do not use recursive checkout: it would also fetch Vector's unrelated nested native dependencies. CI/agent checkout should clone the root repository normally and run the same bootstrap script.

## 5. Initial validation target

The first device/ROM combination for feasibility testing is the OnePlus Ace 6T running DerpFest Android 17. This is a development target, not a promise of universal device or ROM compatibility.

Record the exact ROM build, Android build, root provider, Vector framework and Manager versions, and CuM build for each system-hook experiment. Use `docs/VECTOR_DEVICE_VALIDATION.md` for the acceptance sequence and `scripts/collect-vector-diagnostics.sh` to collect ADB evidence.

## 6. Open technical questions

1. Which Launcher base provides the best combination of Android 17 support, reliable backup/restore, source availability, and long-term maintainability?
2. Which system input hook can observe and safely intercept the intended Home/Recents gesture without breaking normal navigation or causing duplicate actions?
3. Can the target ROM expose enough transition state to synchronize custom UI with real app-window movement, or can CuM only animate its own overlay?
4. What is the safest IPC contract between the system-side hook and the CuM app process, including process death, service restart, event ordering, and gesture cancellation?
5. Which privileged APIs or hooks are required to enumerate, launch, dismiss, and animate real recent tasks on Android 17?
6. Which window type/layer is appropriate for the custom transition and Recent UI, and what are its focus, touch, security, and z-order limitations?
7. How should Launcher backup/restore and Paged-Wallpaper backup/restore remain independent while still supporting one user-facing export/import operation?
8. Which pieces of the current Paged-Wallpaper implementation can be extracted into an independent feature module without tying it to the existing WallpaperService renderer?

## 7. Milestones

1. **Reference environment:** initialize the pinned libxposed API/service/example, Vector, XGesture, and EdgeX sources; inspect the Javadocs and record exact source locations relevant to lifecycle, hooks, service binding, scopes, and input interception.
2. **Launcher evaluation:** compare candidate launchers against the criteria in section 3.1; do not fork until a baseline is selected.
3. **System-hook proof of concept:** log a narrowly scoped gesture/input event on the target ROM; prove cancellation/dispatch behavior and recovery before showing custom UI.
4. **IPC proof of concept:** pass lifecycle events from the system-side component to a minimal CuM process receiver, including cancellation and process restart.
5. **Workspace proof of concept:** maintain real page progress in a Launcher workspace and render a multi-page wallpaper from that state.
6. **Recent UI proof of concept:** draw the desired vertical layout, then separately validate access and control of actual recent tasks.
7. **Integrated transition design:** only after the previous capabilities are proven, coordinate app launch/close transitions, task bounds, wallpaper, and custom Recents.

## 8. How this document is maintained

This document is the source of truth for **intended product behavior and accepted design decisions**.

- Update sections in place when the user confirms a feature's final form or explicitly chooses a design.
- Use the decision labels above. Never upgrade an agent's suggestion, an experiment, or an unverified assumption to **LOCKED** without user confirmation.
- Keep alternatives and unresolved questions under **OPEN** or **DIRECTION** until they are decided.
- When a design decision changes, update the relevant table/section and remove stale contradictory statements in the same change.
- Do not append a dated changelog here. Git history records edits; this document describes the current decision state.
- Keep `ARCHITECTURE.md` focused on what is actually present in the repository. Update it when implementation, module layout, data flow, or runtime behavior changes.
- Keep `README.md` focused on project orientation and setup; link to this document rather than duplicating the full design.
