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
5. Choose **Left edge**, **Right edge**, or both. The selection is saved by the app and sent to system_server.
6. Tap **Enable observer**. The small floating emergency-stop pill appears before the input filter is activated.

## Visual test area

1. Tap **Open gesture test area**. A centered CuM test card should appear above the current app.
2. Tap the screen outside the card. The card should update with an input sample and coordinates. This confirms whether the system input path is reaching CuM.
3. Swipe inward from a selected edge. The card should report the edge touch and, if recognized, the completed edge swipe. The small stop pill also briefly changes to show the detected edge.
4. Tap the centered card itself to close the test area. The stop pill and observer remain active.

The card is owned by system_server, not by the CuM Activity. If the normal Android Back gesture navigates away from the app underneath it, the test card remains visible until tapped.

## Observer behavior

- Left edge: start near the left edge and swipe right/inward by at least roughly 72dp.
- Right edge: start near the right edge and swipe left/inward by at least roughly 72dp.
- A gesture must complete within 900ms and must not be strongly diagonal.
- The original Android input event is passed through unchanged. Android Back continues to work normally.

## Diagnosing a failed test

- **The test card never appears:** the system-server hook did not handle the show command, or the privileged overlay could not be created. Check the LSPosed log for `CuM:` messages.
- **The card appears but never updates when you tap outside it:** the InputManagerService input-filter path is not reaching CuM. This is a hook/filter activation issue, not a gesture-threshold issue.
- **The card updates for touches but says an edge is disabled:** enable that edge in the app and re-arm the observer.
- **The card reports an edge touch but no completed swipe:** the event stream is alive, but the swipe did not meet the direction, distance, duration, or diagonal threshold.
- **The card reports the completed swipe:** edge observation is working. Android Back still runs because this POC deliberately does not consume it.

## Emergency stop and recovery

Tap the floating **CuM POC · ON · STOP** pill. This immediately disarms observation and removes the pass-through filter if CuM installed it. The center test card, if open, can be closed separately by tapping it.

The POC starts disarmed after every system_server restart. To recover if the overlay or hook misbehaves, disable CuM in LSPosed and reboot.

## What this POC proves

- Whether the LSPosed module loads in the target system_server process.
- Whether CuM can create and dismiss an interactive system-layer test card.
- Whether touch events reach the hooked InputManagerService path.
- Whether configured left/right edge swipes can be recognized without consuming the original event.

It does not prove that CuM can intercept/cancel Android Back or Home, control app-window transition progress, replace the real Recents task stack, or work on other Android versions and ROMs.

## Build

The CI workflow runs tests and assembles `:app:assembleDebug`. Locally, with Android SDK 36 installed:

```bash
bash scripts/gradle.sh :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. This POC currently does not publish a Release APK; release signing must be configured before distributing a stable update channel.

## Build distribution

Feature-branch pushes run the Android build workflow and refresh that branch's rolling GitHub Pre-release. The POC APK is debug-signed, not a stable release-signed APK. A new CI runner may generate a different debug certificate, so Android may reject an in-place update; uninstall the earlier POC build before installing a later preview when that happens.

The repository default branch does not publish a stable `latest` APK while the POC is debug-signed and release signing is not configured. Stable publishing should be enabled only after release signing is configured and the POC has passed device testing.

### Obtainium

The branch preview is a rolling GitHub Pre-release. In Obtainium's GitHub source options, enable **Include pre-releases** and **Use release title as version string**. The title contains the generated version (for example, `CuM POC Preview v0.1.25 - poc/system-server-edge-gesture`) and the APK asset is named `CuM-v0.1.25.apk`. If you configured an APK filename filter, set it to `^CuM-v.*\\.apk# Gesture observer POC: setup and test

This is a narrowly scoped LSPosed proof of concept. It is not the CuM Launcher, does not replace Android Recents, and does not consume navigation gestures.

## Target

First test target: OnePlus Ace 6T running DerpFest Android 17, with an LSPosed-compatible framework.

The module uses the legacy Xposed API 82 entry format and is scoped to the package named `android` (System Framework / system_server).

## Install and activate

1. Build and install the CuM debug APK.
2. In LSPosed, enable **CuM POC** and select the **android / System Framework** scope.
3. Reboot so the system_server hook is loaded.
4. Open CuM. The app should report that the system hook is ready.
5. Choose **Left edge**, **Right edge**, or both. The selection is saved by the app and sent to system_server.
6. Tap **Enable observer**. The small floating emergency-stop pill appears before the input filter is activated.

## Visual test area

1. Tap **Open gesture test area**. A centered CuM test card should appear above the current app.
2. Tap the screen outside the card. The card should update with an input sample and coordinates. This confirms whether the system input path is reaching CuM.
3. Swipe inward from a selected edge. The card should report the edge touch and, if recognized, the completed edge swipe. The small stop pill also briefly changes to show the detected edge.
4. Tap the centered card itself to close the test area. The stop pill and observer remain active.

The card is owned by system_server, not by the CuM Activity. If the normal Android Back gesture navigates away from the app underneath it, the test card remains visible until tapped.

## Observer behavior

- Left edge: start near the left edge and swipe right/inward by at least roughly 72dp.
- Right edge: start near the right edge and swipe left/inward by at least roughly 72dp.
- A gesture must complete within 900ms and must not be strongly diagonal.
- The original Android input event is passed through unchanged. Android Back continues to work normally.

## Diagnosing a failed test

- **The test card never appears:** the system-server hook did not handle the show command, or the privileged overlay could not be created. Check the LSPosed log for `CuM:` messages.
- **The card appears but never updates when you tap outside it:** the InputManagerService input-filter path is not reaching CuM. This is a hook/filter activation issue, not a gesture-threshold issue.
- **The card updates for touches but says an edge is disabled:** enable that edge in the app and re-arm the observer.
- **The card reports an edge touch but no completed swipe:** the event stream is alive, but the swipe did not meet the direction, distance, duration, or diagonal threshold.
- **The card reports the completed swipe:** edge observation is working. Android Back still runs because this POC deliberately does not consume it.

## Emergency stop and recovery

Tap the floating **CuM POC · ON · STOP** pill. This immediately disarms observation and removes the pass-through filter if CuM installed it. The center test card, if open, can be closed separately by tapping it.

The POC starts disarmed after every system_server restart. To recover if the overlay or hook misbehaves, disable CuM in LSPosed and reboot.

## What this POC proves

- Whether the LSPosed module loads in the target system_server process.
- Whether CuM can create and dismiss an interactive system-layer test card.
- Whether touch events reach the hooked InputManagerService path.
- Whether configured left/right edge swipes can be recognized without consuming the original event.

It does not prove that CuM can intercept/cancel Android Back or Home, control app-window transition progress, replace the real Recents task stack, or work on other Android versions and ROMs.

## Build

The CI workflow runs tests and assembles `:app:assembleDebug`. Locally, with Android SDK 36 installed:

```bash
bash scripts/gradle.sh :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. This POC currently does not publish a Release APK; release signing must be configured before distributing a stable update channel.

## Build distribution

Feature-branch pushes run the Android build workflow and refresh that branch's rolling GitHub Pre-release. The POC APK is debug-signed, not a stable release-signed APK. A new CI runner may generate a different debug certificate, so Android may reject an in-place update; uninstall the earlier POC build before installing a later preview when that happens.

.

The preview tag itself remains constant by design. Without the release-title option, a GitHub source that uses the tag as its version may keep seeing the same version even after the rolling Release has been refreshed.
