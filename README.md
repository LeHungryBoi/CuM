# CuM — Control ur MultiVerse

CuM is an Android launcher and system-interaction project exploring a controllable multi-page workspace, integrated wallpaper rendering, gesture-driven navigation, app transitions, and a custom Recent Tasks experience.

The repository currently contains an experimental LSPosed gesture-observer POC. It is not yet a complete Launcher, and it does not replace Android's native Recents or control app-window transition animations.

## Start here

- **[Project design](docs/PROJECT_DESIGN.md):** product direction, confirmed decisions, POC boundaries, reference repositories, open questions, and milestones.
- **[Architecture](ARCHITECTURE.md):** the current Android app, system-server hook, IPC path, and floating stop control.
- **[Agent instructions](AGENTS.md):** engineering conventions and the mandatory rule for keeping the central design current.
- **[POC testing guide](docs/POC_TESTING.md):** LSPosed setup, manual test, emergency stop, and recovery.

## Current POC

The first POC observes a right-edge swipe inside Android's `system_server` process without consuming or modifying the original input stream. When enabled, it shows a floating **CuM POC · ON · STOP** pill. Tap that pill to disarm the observer immediately.

The POC starts disabled after every system-server restart. It requires LSPosed with CuM enabled for the `android` / System Framework scope. The floating stop control must appear before input observation is armed.

This is a ROM-sensitive system hook experiment. It has not been confirmed on-device yet. Read the testing guide and recovery steps before enabling it.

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
- Treat root/LSPosed hooks, Accessibility, Shizuku, and ordinary overlays as different integration mechanisms.
- Treat upstream repositories as pinned research references, not build dependencies.
- Do not depend on QuickSwitch.
