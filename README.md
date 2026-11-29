# CuM — Control ur MultiVerse

CuM is an Android launcher and system-interaction project exploring a controllable multi-page workspace, integrated wallpaper rendering, gesture-driven navigation, app transitions, and a custom Recent Tasks experience.

The repository currently contains an experimental Vector/libxposed gesture-observer POC. It is not yet a complete Launcher, and it does not replace Android's native Recents or control app-window transition animations.

## Start here

- **[Project design](docs/PROJECT_DESIGN.md):** product direction, confirmed decisions, POC boundaries, reference repositories, open questions, and milestones.
- **[Architecture](ARCHITECTURE.md):** the current Android app, system-server hook, IPC path, and floating/test overlays.
- **[Agent instructions](AGENTS.md):** engineering conventions and the mandatory rule for keeping the central design current.
- **[Vector setup and troubleshooting](docs/VECTOR.md):** CuM's modern libxposed module, System Framework scope, startup diagnostics, and reference projects.
- **[POC testing guide](docs/POC_TESTING.md):** Vector setup, configurable edge tests, diagnostics, emergency stop, and recovery.

## Current POC

The POC observes inward swipes from configurable left and right screen edges inside Android's `system_server` process. Choose either edge or both in the app, then enable the observer.

**Open gesture test area** displays a centered, tappable card owned by system_server. Tap outside the card to check whether touch events are reaching CuM; swipe inward from an enabled edge to check recognition. The card shows the latest touch/gesture diagnostic and remains visible if Android Back navigates away from the app underneath. Tap the card itself to close the test area.

A separate floating **CuM POC · ON · STOP** pill remains available while observation is armed. Tap it to disarm immediately. The POC starts disabled after every system-server restart.

This is still observer-only: the original Android input stream is not consumed or modified, so Android Back continues to work normally. The hook and overlay behavior are ROM-sensitive and have not been confirmed on-device yet. Read the testing guide and recovery steps before enabling it.

## Download and build

Pushes to a non-default branch build a debug APK and refresh that branch's rolling GitHub Pre-release. Pull requests build and test but do not publish a Release. The POC preview is debug-signed; later previews may require uninstalling the previous build before installing an updated one.

The default branch does not publish a stable `latest` APK until release signing is configured and the POC is ready for stable distribution.

For a local build, with Android SDK 36 installed:

```bash
bash scripts/gradle.sh :app:testDebugUnitTest :app:assembleDebug
```

## Reference repositories

EdgeX and XGesture are pinned read-only Git submodules under `references/`.

Clone them with CuM:

```bash
git clone --recurse-submodules https://github.com/LeHungryBoi/CuM.git
```

For an existing clone:

```bash
bash scripts/bootstrap-references.sh
```

## Project principles

- Keep the Launcher, system bridge, and Paged-Wallpaper feature separated by responsibility.
- Keep Paged-Wallpaper settings, assets, and backup data independent from generic Launcher settings.
- Treat root/Vector hooks, Accessibility, Shizuku, and ordinary overlays as different integration mechanisms.
- Treat upstream repositories as pinned research references, not build dependencies.
- Do not depend on QuickSwitch.
