# CuM — Control ur MultiVerse

> Central product and technical design document. This records the intended product, confirmed decisions, current architectural direction, and unresolved questions. It is not a changelog and must not be treated as a description of implemented code.

## 1. Purpose and status

CuM (Control ur MultiVerse) is an Android launcher and system-interaction project exploring a more controllable home-screen experience: a multi-page workspace with integrated wallpaper rendering, custom app transitions, gesture-driven navigation, and a user-defined Recent Tasks experience.

The project is at the design and feasibility stage. This document intentionally distinguishes decisions from ideas that still need experiments. The repository currently contains project guidance and a system-hook feasibility POC, not a finished Launcher.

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
| LOCKED | Keep EdgeX and XGesture as external source references using Git submodules under `references/`. | Pin upstream commits; initialize references during agent setup; treat them as read-only. |
| LOCKED | Maintain this central design document. | Agents must update it when a feature's final form or a project decision is explicitly confirmed. |
| DIRECTION | The first gesture POC should be observer-only and preserve the original Android input stream. | Validate gesture visibility first; do not consume or cancel Back/Home until a separate design and recovery test is approved. |
| LOCKED | Any armed gesture POC must show a floating emergency-stop control before input observation is enabled. | If the stop control cannot be shown, refuse to arm. The observer starts disabled after every system-server restart. |
| DIRECTION | Prefer root/Vector-level input interception research over ROM-specific SystemUI patches. | Study system input hooks and a small system bridge; validate on the target ROM before committing to the design. |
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

The current preferred investigation path is a small Vector by JingMatrix module using the modern libxposed API. It observes or intercepts the relevant system input in system_server, then communicates with the CuM application process.

EdgeX is the primary reference for Xposed hooks running in the `android` / `system_server` process. XGesture is a reference for gesture recognition, overlay UI, multi-privilege integration, and task-switcher-style panels.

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

These are pinned, read-only research sources. They are not Gradle dependencies, runtime components, or instructions to copy their implementation wholesale.

### 4.1 EdgeX

- Repository: https://github.com/fcmfcm1999/EdgeX
- Local path: `references/EdgeX/`
- Pinned upstream commit: `a48ec9b15fdcda75bb9c34e218eaaa69bcb42a31`
- License: GPL-3.0
- Primary use: Vector/libxposed module architecture for Android 15+, hooks in `android` / `system_server`, system input and hardware-key handling, action dispatch, and system-side overlay examples.
- Compatibility note (checked 2026-11-29): its current README identifies Pixel 9 / Android 16, an Android 16 emulator, and an Android 17 emulator (Vector 2.2) as tested environments. That is not evidence of compatibility with CuM's target device/ROM.

Study EdgeX first when investigating system-process hook entry points, input interception, system actions, and cross-process configuration/dispatch.

### 4.2 XGesture

- Repository: https://github.com/qpst4/XGesture
- Local path: `references/XGesture/`
- Pinned upstream commit: `d5781e60b5c53982e34cf4469021f170e8148fb7`
- License: AGPL-3.0
- Primary use: Android gesture pipelines, Accessibility-based detection, Root/Shizuku/KernelSU/Magisk and optional LSPosed integration, overlay/panel UI, and task-switcher-style interaction patterns.
- Compatibility note: its README describes Android 12+ support and a multi-privilege architecture. This does not mean it replaces the native Quickstep/Recents provider.

Study XGesture for application-side gesture processing, overlay lifecycle, panel interaction, and UI organization. Do not assume its task-switcher feature is a full replacement for system Recents.

### 4.3 Vector and libxposed integration

- CuM targets Vector by JingMatrix using the modern libxposed module API. Setup, metadata, `system` scope, lifecycle, and status-handshake diagnostics are documented in [`docs/VECTOR.md`](VECTOR.md).
- The module uses `XposedModule` and `onSystemServerStarting()`; it does not use the legacy `de.robv.android.xposed` API or the `xposed_init` asset format.
- The module scope is `system` (System Framework / system_server), not the separate `android` system UI process. Re-check Vector/libxposed upstream sources before changing the API target or scope.

### 4.4 Reference-source rules

- Keep both repositories as separate Git submodules. Do not vendor their files into CuM.
- Do not edit files inside a submodule as part of ordinary CuM work.
- Do not run `git submodule update --remote` automatically. Update a pin only when intentionally reviewing an upstream change.
- When citing a reference in code or a design discussion, identify the repository and exact source file/path or commit where practical.
- Before copying, adapting, linking, or distributing upstream code, inspect its current license and relevant notices. EdgeX is GPL-3.0; XGesture is AGPL-3.0. Assess the obligations for the actual way code will be reused and distributed.
- A submodule pin is a reproducibility mechanism, not a declaration that the upstream project is compatible with CuM.

Initialize the references after cloning:

```bash
git clone --recurse-submodules https://github.com/LeHungryBoi/CuM.git
```

Or, for an existing clone:

```bash
bash scripts/bootstrap-references.sh
```

A normal `git clone` does not initialize submodules unless `--recurse-submodules` is supplied. CI/agent checkout steps must explicitly enable recursive submodules or run the bootstrap script.

## 5. Initial validation target

The first device/ROM combination for feasibility testing is the OnePlus Ace 6T running DerpFest Android 17. This is a development target, not a promise of universal device or ROM compatibility.

Record the exact ROM build, Android build, root provider, Vector framework version, and relevant module versions for each system-hook experiment.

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

1. **Reference environment:** initialize the pinned submodules and document the exact source locations relevant to input hooks and overlays.
2. **Launcher evaluation:** compare candidate launchers against the criteria in section 3.1; do not fork until a baseline is selected.
3. **System-hook observer POC:** receive configured left/right edge swipes in `system_server` without consuming or changing the original MotionEvent stream. Show the floating emergency-stop pill before arming, start disarmed after every system-server restart, and provide a system-owned centered test card that displays input diagnostics and can be dismissed by tapping it.
4. **Gesture-control feasibility:** only after the observer POC is stable, separately investigate how to cancel or redirect a gesture safely. Do not silently turn the observer into an input-consuming hook.
5. **IPC proof of concept:** pass lifecycle events from the system-side component to a minimal CuM process receiver, including cancellation and process restart.
6. **Workspace proof of concept:** maintain real page progress in a Launcher workspace and render a multi-page wallpaper from that state.
7. **Recent UI proof of concept:** draw the desired vertical layout, then separately validate access and control of actual recent tasks.
8. **Integrated transition design:** only after the previous capabilities are proven, coordinate app launch/close transitions, task bounds, wallpaper, and custom Recents.

## 8. How this document is maintained

This document is the source of truth for **intended product behavior and accepted design decisions**.

- Update sections in place when the user confirms a feature's final form or explicitly chooses a design.
- Use the decision labels above. Never upgrade an agent's suggestion, an experiment, or an unverified assumption to **LOCKED** without user confirmation.
- Keep alternatives and unresolved questions under **OPEN** or **DIRECTION** until they are decided.
- When a design decision changes, update the relevant table/section and remove stale contradictory statements in the same change.
- Do not append a dated changelog here. Git history records edits; this document describes the current decision state.
- Keep `ARCHITECTURE.md` focused on what is actually present in the repository. Update it when implementation, module layout, data flow, or runtime behavior changes.
- Keep `README.md` focused on project orientation and setup; link to this document rather than duplicating the full design.

## 9. Current gesture observer POC

The first implementation experiment is deliberately smaller than the eventual system-navigation design.

### Confirmed POC behavior

- The Vector/libxposed module is scoped to `system` (System Framework / system_server).
- The user can independently enable left-edge and right-edge inward-swipe recognition from the CuM app; right edge is the default.
- The original input event is forwarded unchanged. The hook must not consume, cancel, rewrite, or delay the user's Back/Home input.
- The app process can configure, arm, or disarm the observer through explicit, package-scoped command/status broadcasts.
- Before arming input observation, system_server must display an interactive floating emergency-stop pill. If the overlay cannot be displayed, do not enable observation.
- The app can open a separate centered test card owned by system_server. The card displays input samples and gesture-recognition results, and tapping the card closes it without disarming the observer.
- Tapping the emergency-stop pill disarms the observer immediately, resets its gesture state, removes an input filter only when CuM itself installed that filter, and removes the pill.
- The observer starts disabled after every system-server restart. It is opt-in for each test session.
- If the system hook or stop control behaves incorrectly, the recovery path is to disable CuM's Vector module and reboot.

### Technical scope

The current implementation investigates the `InputManagerService.filterInputEvent` path. If no input filter is registered, a pass-through filter may be installed so the native input dispatcher activates that path. The pass-through implementation must forward every event with its original policy flags. If another filter is already registered, do not replace it.

The POC overlays are created from system_server using a system overlay window type. The center test card is independent from the CuM Activity, so it remains present if Android Back navigates away from the app underneath it. The overlays are not the final Recents surface and do not grant CuM ownership of Android task transitions.

### Explicit non-goals

- No gesture consumption or system-navigation replacement.
- No interception of Home, Back, or Recents actions.
- No custom Recent Tasks/task-card UI.
- No app-window animation progress, source icon bounds, or transition synchronization.
- No Launcher fork or Paged-Wallpaper integration yet.
- No claim of compatibility beyond a successful test on the target device/ROM.

### Acceptance checks

1. Vector dispatches the modern libxposed module through the `system` scope on the target device.
2. The app reports hook readiness after system_server initializes InputManagerService.
3. Enabling the observer shows the floating stop pill before arming.
4. The centered test card can be opened and dismissed by tapping it.
5. A tap outside the card updates the card with a system input sample.
6. An inward swipe from each enabled edge is reported by CuM.
7. Android's original Back behavior still works after the POC sees the gesture.
8. Tapping the pill stops observation and removes the CuM-owned filter, if one was installed.
9. Rebooting leaves the observer disabled until explicitly enabled again.

A successful observer POC proves only that the selected input path, gesture recognizer, and kill-switch/test overlays work on the tested ROM. It does not prove that CuM can safely replace system navigation or control Recents.
