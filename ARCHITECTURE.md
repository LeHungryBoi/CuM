# Architecture

> Describe what is actually present in this repository, not the complete future product design and not a changelog. See `docs/PROJECT_DESIGN.md` for intended product behavior and accepted design decisions.

## Overview

CuM currently contains an experimental Android system-server gesture-observer POC plus its project guidance and pinned source references. The POC uses the legacy Xposed API 82 entry format and is intended for LSPosed scope `android` (System Framework / system_server). It does not yet provide a Launcher, custom Recents, app-window transition control, or integrated Paged-Wallpaper rendering.

## Repository map

```text
.
├── .github/workflows/
│   ├── android-build.yml.example
│   └── build.yml                  # POC debug build and unit-test workflow
├── app/
│   ├── src/main/
│   │   ├── assets/xposed_init      # Legacy Xposed module entry point
│   │   ├── java/com/lehungryboi/cum/
│   │   │   ├── PocContract.kt      # App/system-server broadcast contract
│   │   │   ├── gesture/            # Non-consuming right-edge swipe recognizer
│   │   │   ├── hook/               # Xposed entry, input bridge, runtime, stop pill
│   │   │   └── ui/                 # Minimal POC enable/status Activity
│   │   ├── res/                    # App strings and resources
│   │   └── AndroidManifest.xml
│   ├── src/test/                   # Deterministic gesture-recognition tests
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── docs/
│   ├── PROJECT_DESIGN.md           # Central product and technical design
│   ├── POC_TESTING.md              # Device setup, manual test, and recovery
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

- `PocContract` defines the explicit package-scoped command and status broadcast actions shared with system_server.
- `ui/MainActivity` is a minimal status/control surface. It lets the user arm or disarm the observer and displays hook readiness, the last detected gesture, and any error.
- The Activity does not perform input interception. It communicates with the system-side hook through explicit broadcasts.

### system_server process

- `hook/MainHook` loads only for package `android` and installs the system-server runtime.
- `hook/SystemServerRuntime` hooks `InputManagerService.filterInputEvent` and initializes after `InputManagerService.start()`. It handles the app's arm/disarm commands, checks the sender UID, observes MotionEvents, and publishes status.
- `hook/InputFilterBridge` activates the input-filter path. If no existing filter is registered, it installs a CuM-owned pass-through `IInputFilter` proxy that forwards the original event and policy flags. It does not replace an existing filter. On disarm it removes the filter only if CuM owns the currently registered instance.
- `gesture/RightEdgeSwipeRecognizer` recognizes a right-edge swipe moving inward. It does not mutate, consume, or cancel the original input stream.
- `hook/PocOverlayController` creates the floating system-layer emergency-stop pill from system_server. The observer refuses to arm if this control cannot be displayed. Tapping it disarms the observer and removes the CuM-owned filter, if any.

## Data and control flow

1. The user installs the debug APK, enables CuM in LSPosed for `android`, and reboots.
2. `InputManagerService.start()` initializes the system-side runtime and reports hook readiness to the app.
3. The app sends an explicit arm command to the `android` package.
4. system_server creates the emergency-stop pill first. Only after this succeeds does it activate the input observer.
5. A right-edge swipe is recognized from the input event stream. The original event is left untouched and continues through Android's normal navigation handling.
6. The system-side runtime briefly changes the pill label and sends a status update to the app.
7. The user can tap the pill or the app's Disable control to disarm observation. A system_server restart returns the observer to the disabled state.

If no input filter is present, the bridge registers a pass-through filter so the native input dispatcher calls the hooked path. If another input filter is already registered, CuM leaves it in place and observes the existing path. The exact behavior must be validated on the target ROM.

## Persistence and lifecycle

The POC's armed state is intentionally in-memory only. It is not restored after process/device restart; each new system_server session begins disarmed. This avoids silently re-enabling a system-wide input hook after reboot.

No Launcher settings, Paged-Wallpaper configuration/assets, or Recent Tasks state are implemented yet. The intended independent persistence boundary for Paged-Wallpaper remains in `docs/PROJECT_DESIGN.md`.

## Safety and limitations

- The POC is observer-only. It does not consume Back/Home/Recents gestures.
- The floating stop pill is shown before the observer is armed; if the overlay fails, arming is refused.
- The system-server input-filter path is privileged and ROM/version-sensitive. A broken pass-through implementation could affect input dispatch. Recovery is to disable the CuM module in LSPosed and reboot.
- The current implementation is not proven on-device yet. Build success alone does not prove the LSPosed hook or overlay works on the target ROM.
- The POC does not control app transition progress or actual Recent Tasks.
- QuickSwitch is not a supported or planned integration dependency.

## Build and verification

- `.github/workflows/build.yml` runs the gesture-recognizer unit tests and assembles the debug APK.
- `scripts/gradle.sh` bootstraps Gradle 8.13 for local builds.
- `docs/POC_TESTING.md` contains LSPosed setup, test steps, acceptance criteria, and recovery instructions.
- No release signing or stable APK publishing is configured for this POC yet.

## Documentation boundaries

- Keep this file aligned with the code and repository contents that currently exist.
- Keep `docs/PROJECT_DESIGN.md` aligned with confirmed product behavior and current architectural decisions.
- Do not copy future design proposals into this file as if they were already implemented.
