# Architecture

> Describe what is actually present in this repository, not the complete future product and not a changelog. See `docs/PROJECT_DESIGN.md` for intended product behavior and accepted design decisions.

## Overview

CuM currently contains an experimental Android system-server gesture-observer POC plus its project guidance and pinned source references. The POC uses Vector by JingMatrix with the modern libxposed API and targets the `system` scope (System Framework / system_server). It does not yet provide a Launcher, custom Recents, app-window transition control, or integrated Paged-Wallpaper rendering.

## Repository map

```text
.
├── .github/workflows/
│   ├── android-build.yml.example
│   └── build.yml                  # POC debug build and unit-test workflow
├── app/
│   ├── src/main/
│   │   ├── resources/META-INF/xposed/ # Vector libxposed entry and scope metadata
│   │   ├── java/com/lehungryboi/cum/
│   │   │   ├── PocContract.kt      # App/system-server broadcast contract
│   │   │   ├── gesture/            # Configurable left/right edge recognizer
│   │   │   ├── hook/               # Vector/libxposed entry, input bridge, runtime, overlays
│   │   │   └── ui/                 # POC settings, status, and test-area launcher
│   │   ├── res/                    # App strings and resources
│   │   └── AndroidManifest.xml
│   ├── src/test/                   # Deterministic gesture-recognition tests
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── docs/
│   ├── PROJECT_DESIGN.md           # Central product and technical design
│   ├── POC_TESTING.md              # Device setup, diagnostics, manual test, recovery
│   ├── VECTOR.md                   # Vector/libxposed scope and hook diagnostics
│   ├── PROJECT_SETUP.md
│   ├── RELEASE_SIGNING.md
│   └── RELEASE_WORKFLOW.md
├── references/
│   ├── EdgeX/                      # Pinned, read-only Git submodule
│   └── XGesture/                   # Pinned, read-only Git submodule
├── scripts/
│   ├── bootstrap-references.sh
│   └── gradle.sh                   # Downloads/uses the pinned local Gradle distribution
├── .gitmodules
├── AGENTS.md
├── ARCHITECTURE.md
├── README.md
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```

The contents of `references/EdgeX/` and `references/XGesture/` are owned by their upstream repositories. They are pinned research sources, not Gradle dependencies.

## Runtime components

### App process

- `PocContract` defines explicit package-scoped configuration, arm/disarm, test-area, and status broadcasts shared with system_server.
- `ui/MainActivity` lets the user independently enable left and right edge detection, arm/disarm the observer, open the system-owned test panel, inspect the most recent input diagnostic, and manually probe Vector hook readiness. The probe times out after 2.5 seconds with setup/logging guidance instead of leaving the action controls silently disabled.
- The Activity persists only the edge selections. It does not perform input interception. It communicates with the system-side hook through explicit broadcasts.

### system_server process

- Vector loads `hook/MainHook` through `META-INF/xposed/java_init.list` for the explicit `system` scope. Its `onSystemServerStarting()` callback supplies the system-server class loader and installs the runtime.
- `hook/SystemServerRuntime` hooks `InputManagerService.filterInputEvent` and initializes after `InputManagerService.start()`. It handles configuration, arm/disarm and test-area commands, checks the sender UID, observes MotionEvents, and publishes status.
- `hook/InputFilterBridge` activates the input-filter path. If no existing filter is registered, it installs a CuM-owned pass-through `IInputFilter` proxy that forwards the original event and policy flags. It does not replace an existing filter. On disarm it removes the filter only if CuM owns the currently registered instance.
- `gesture/EdgeSwipeRecognizer` recognizes an inward swipe from each enabled screen edge. It does not mutate, consume, or cancel the original input stream.
- `hook/PocOverlayController` creates two independent system-layer windows: the floating emergency-stop pill and a centered tappable test card. The observer refuses to arm if the stop pill cannot be displayed. Tapping the stop pill disarms the observer; tapping the test card closes only that card.

## Data and control flow

1. The user installs the debug APK, enables CuM in Vector for `system` / System Framework, and reboots.
2. `InputManagerService.start()` initializes the system-side runtime and reports hook readiness to the app.
3. The app sends its saved left/right edge selection to system_server.
4. When the user arms the observer, system_server creates the emergency-stop pill first. Only after this succeeds does it activate the input observer.
5. The app can request a centered test card independently of the observer. The card is owned by system_server, so it remains present if Android Back navigates away from the underlying Activity.
6. Touch-down samples and completed edge gestures update the card and the app's diagnostic status. The original event is left untouched and continues through Android's normal navigation handling.
7. The user can tap the pill or the app's Disable control to disarm observation. Tapping the center card closes only the test card. A system_server restart returns the observer to the disabled state.

If no input filter is present, the bridge registers a pass-through filter so the native input dispatcher calls the hooked path. If another input filter is already registered, CuM leaves it in place and observes the existing path. The exact behavior must be validated on the target ROM.

## Persistence and lifecycle

- The app stores the selected left/right edge toggles in its own preferences.
- The observer's armed state is intentionally in-memory only. It is not restored after process/device restart; each new system_server session begins disarmed.
- The center test card and emergency pill are system_server-owned windows and disappear when system_server restarts.

No Launcher settings, Paged-Wallpaper configuration/assets, or Recent Tasks state are implemented yet. The intended independent persistence boundary for Paged-Wallpaper remains in `docs/PROJECT_DESIGN.md`.

## Safety and limitations

- The POC is observer-only. It does not consume Back/Home/Recents gestures. Android Back may navigate away from the app underneath the center test card.
- The emergency stop pill is shown before the observer is armed; if the pill fails, arming is refused.
- The test card is an independent visual/input diagnostic surface. Its appearance does not by itself prove that the input hook receives events; its changing diagnostic text provides that evidence.
- The system-server input-filter path is privileged and ROM/version-sensitive. A broken pass-through implementation could affect input dispatch. Recovery is to disable the CuM module in LSPosed and reboot.
- Device-level behavior is not verified by a successful CI build alone.
- The POC does not control app transition progress or actual Recent Tasks.
- QuickSwitch is not a supported or planned integration dependency.

## Build and verification

- `.github/workflows/build.yml` runs the gesture-recognizer unit tests and assembles the debug APK.
- `scripts/gradle.sh` bootstraps Gradle 8.13 for local builds.
- `docs/POC_TESTING.md` contains device test steps and recovery instructions. `docs/VECTOR.md` documents the modern libxposed entry point, Vector `system` scope, status handshake, log interpretation, and upstream references.
- No release signing or stable APK publishing is configured for this POC yet.

## Documentation boundaries

- Keep this file aligned with the code and repository contents that currently exist.
- Keep `docs/PROJECT_DESIGN.md` aligned with confirmed product behavior and current architectural decisions.
- Do not copy future design proposals into this file as if they were already implemented.
