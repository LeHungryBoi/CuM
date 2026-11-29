# Gesture observer POC: setup and test

This is a narrowly scoped LSPosed proof of concept. It is not the CuM Launcher, does not replace Android Recents, and does not consume navigation gestures.

## Target

First test target: OnePlus Ace 6T running DerpFest Android 17, with an LSPosed-compatible framework.

The module uses the legacy Xposed API 82 entry format and is scoped to the package named `android` (System Framework / system_server).

## Install and activate

1. Build and install the CuM debug APK.
2. In LSPosed, enable **CuM POC** and select the **android / System Framework** scope.
3. Reboot so the system_server hook is loaded.
4. Open CuM. The app should report that the system hook is ready.
5. Tap **Enable observer**. A floating system-layer pill appears before the input filter is activated.

If the hook does not respond, confirm the module is enabled for the `android` scope and rebooted. Check the LSPosed log for `CuM:` messages.

## Test

1. With the POC armed, swipe inward from the right edge by roughly 72dp or more.
2. The floating pill should briefly change to **RIGHT EDGE SEEN**.
3. The original Android Back gesture should still execute normally.

The POC observes the completed gesture in the system input pipeline but deliberately does not return a consumed result or change the MotionEvent stream.

## Emergency stop

Tap the floating **CuM POC · ON · STOP** pill. This immediately disarms observation, removes the pass-through filter if CuM installed it, and removes the floating pill.

The POC starts disarmed after every system_server restart. To recover if the overlay or hook misbehaves, disable CuM in LSPosed and reboot.

## What a successful test proves

- The LSPosed module loads in the target system_server process.
- CuM can receive touch events through InputManagerService's input-filter path.
- A simple edge gesture can be recognized without consuming the original event.
- CuM can draw an interactive floating system-layer stop control from system_server.

## What it does not prove

- It does not intercept/cancel Android Back or Home.
- It does not control app-window transition progress.
- It does not control or replace the real Recents task stack.
- It does not prove compatibility with other Android versions or ROMs.
- It does not yet implement the final gesture-to-UI IPC or Launcher architecture.

## Build

The CI workflow runs tests and assembles `:app:assembleDebug`. Locally, with Android SDK 36 installed:

```bash
bash scripts/gradle.sh :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. This POC currently does not publish a Release APK; release signing must be configured before distributing a stable update channel.


## Build distribution

Feature-branch pushes run the Android build workflow and refresh that branch's rolling GitHub Pre-release. The POC APK is debug-signed, not a stable release-signed APK. A new CI runner may generate a different debug certificate, so Android may reject an in-place update; uninstall the earlier POC build before installing a later preview when that happens.

The repository default branch does not publish a stable `latest` APK while the POC is debug-signed and release signing is not configured. Stable publishing should be enabled only after a release keystore is configured and the POC has passed device testing.
