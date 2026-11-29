# LSPosed integration and troubleshooting

This guide describes the LSPosed integration CuM actually ships today. It is a CuM-specific checklist, not a copy of the entire LSPosed wiki.

**Last checked:** 2026-11-29  
**CuM integration:** legacy Xposed API 82, loaded in Android's system-server process  
**Current POC target:** OnePlus Ace 6T / DerpFest Android 17

## 1. What CuM currently uses

CuM is currently a **legacy Xposed API** module:

- Gradle dependency: `de.robv.android.xposed:api:82` (compile-only).
- Entry point: `app/src/main/assets/xposed_init`.
- Entry class: `com.lehungryboi.cum.hook.MainHook`.
- Manifest metadata: `xposedmodule`, `xposedminversion=82`, and `xposedscope=android`.
- Hook interface: `IXposedHookLoadPackage`.
- System hook target: `com.android.server.input.InputManagerService` inside system_server.

Do not mix this with the modern libxposed module format. The modern format uses `META-INF/xposed/java_init.list`, `META-INF/xposed/scope.list`, and an `io.github.libxposed.api.XposedModule` entry class. It also changes the hook API and module/framework communication model. Migrating requires a deliberate port of the entry point, scopes, hook code, and bridge; changing one metadata string is not a migration.

Official reference: [Develop Xposed Modules Using Modern Xposed API](https://github.com/LSPosed/LSPosed/wiki/Develop-Xposed-Modules-Using-Modern-Xposed-API).

## 2. Select the correct scope

CuM needs the **System Framework / system_server** scope.

1. Confirm the LSPosed framework itself is active in the root manager and LSPosed Manager reports an active framework.
2. Open LSPosed Manager → Modules → CuM.
3. Enable the CuM module.
4. Open its scope list and select **System Framework**. Depending on the LSPosed Manager version, the underlying target may be displayed as `system`.
5. Do not select the separate `android` system-dialog process (for example, chooser/resolver UI) as a substitute for System Framework.
6. Reboot after enabling CuM or changing its scope.
7. Open CuM and tap **Check LSPosed connection**. The app waits 2.5 seconds for a system-server status response.

### Why the names are confusing

LSPosed changed how it presents the system framework scope. Its API-change note explains that, for historical reasons, the system_server process was represented as package `android` to legacy modules. In the Manager UI the system framework is displayed as `system`, while a separate `android` package is used for system UI/dialog processes. Legacy modules retain their compatibility mapping; modern modules use the corrected scope names.

That is why the Manager's **System Framework** entry is the one CuM needs, even though CuM's legacy manifest still declares `xposedscope=android` and its legacy hook callback checks the historical `android` package name.

Official reference: [LSPosed API Changes](https://docs.lsposed.org/release/api_changes).

## 3. How CuM decides the buttons are enabled

The app process cannot infer activation merely from the LSPosed Manager switch. CuM waits for a real response from its system-server hook.

The expected startup path is:

1. LSPosed dispatches CuM's `MainHook.handleLoadPackage()` in the system framework process.
2. CuM finds and hooks `InputManagerService`.
3. After `InputManagerService.start()`, CuM obtains the system context and registers its command receiver.
4. CuM sets `hookReady=true` and sends a status response to the app.
5. Only then does the app enable the test-area and observer controls.

The three test controls are intentionally gated on this handshake. If the hook never responds, they stay disabled. The **Check LSPosed connection** button remains available and reports a timeout instead of leaving the screen in a permanent generic waiting state.

A successful handshake proves that the module attached to system_server and registered the bridge. It does not, by itself, prove that the input events are reaching the gesture hook.

## 4. Read the LSPosed log

Open LSPosed Manager → Logs and filter/search for `CuM`. After a full reboot, the expected progression includes messages similar to:

| Log message | Meaning |
| --- | --- |
| `handleLoadPackage received package=...` | LSPosed dispatched the legacy entry callback. |
| `matched system_server; beginning hook installation.` | CuM recognized the system framework process. |
| `Hooked InputManagerService.filterInputEvent.` | CuM installed the input-event method hook. |
| `System-framework hooks installed; waiting for InputManagerService.start().` | The hook methods were registered; CuM is waiting for the service startup callback. |
| `InputManagerService is ready.` | The system context and command/status broadcast bridge were attached. |

Interpret the first missing step:

- **No CuM log entries at all:** LSPosed may not be dispatching the module. Re-check framework activation, CuM's module switch, the System Framework scope, and reboot state.
- **Entry callback appears, but no “matched system_server” line:** the process/package identity did not match CuM's current legacy callback filter. Record the package and process names shown in the first line.
- **“matched system_server” appears, followed by an installation error:** the problem is in the system-server hook installation or an Android/ROM API mismatch. Capture the full exception, not just the final line.
- **“System-framework hooks installed” appears, but no “InputManagerService is ready”:** the service startup attachment did not complete. Check for an exception around `InputManagerService.start()` / `attachSystemServer()`.
- **The app reports hook ready, but observer activation fails:** read the detailed error shown in the app. This is past the initial LSPosed-loading handshake and may involve the input-filter bridge or the emergency-stop overlay.
- **The test card appears but does not update for touch input:** the system hook and command bridge work, but the input-filter path is not delivering MotionEvents. This is not a gesture-threshold problem.

When reporting a failure, include the device/ROM build, Android version, root provider, LSPosed framework version, CuM version/build number, the selected scope, and the CuM log lines around startup.

## 5. Recovery

The POC is observer-only and starts disarmed after each system-server restart. If the overlay or input path behaves incorrectly:

1. Disable CuM in LSPosed.
2. Reboot.
3. Re-open CuM only after the device has restarted.

Do not try to recover a broken system input hook by repeatedly enabling/disabling the observer.

## 6. Source references

These are the specific sources used to check CuM's integration assumptions:

- **LSPosed official docs**
  - [How to use it](https://github.com/LSPosed/LSPosed/wiki/How-to-use-it): module activation and scope selection.
  - [API Changes](https://docs.lsposed.org/release/api_changes): legacy `android` versus Manager `system` naming.
  - [Modern Xposed API](https://github.com/LSPosed/LSPosed/wiki/Develop-Xposed-Modules-Using-Modern-Xposed-API): modern entry-point, scope, and hook API differences.
- **EdgeX** — [fcmfcm1999/EdgeX](https://github.com/fcmfcm1999/EdgeX), pinned at `a48ec9b15fdcda75bb9c34e218eaaa69bcb42a31` (GPL-3.0). Relevant paths: `app/src/main/AndroidManifest.xml`, `app/src/main/assets/xposed_init`, `app/src/main/java/com/fan/edgex/hook/MainHook.kt`, and `app/src/main/java/com/fan/edgex/config/ModuleActivationState.kt`. Its README documents Android 15+ and lists Android 17 AVD testing.
- **XGesture** — [qpst4/XGesture](https://github.com/qpst4/XGesture), pinned at `d5781e60b5c53982e34cf4469021f170e8148fb7` (AGPL-3.0). Relevant paths: `app/src/main/resources/META-INF/xposed/java_init.list`, `app/src/main/resources/META-INF/xposed/scope.list`, `app/src/main/java/com/slideindex/app/xposed/SlideIndexLibXposedModule.kt`, and `app/src/main/java/com/slideindex/app/xposed/bridge/ModuleBridgeStatusProbe.kt`. It is a useful modern-API and status-probe reference, not a drop-in implementation for CuM's legacy API.

At the time checked, both submodule pins matched their respective upstream default-branch HEAD commits (EdgeX: 2026-11-29; XGesture: 2026-11-28). Keep them pinned for reproducible research. Review upstream changes deliberately; do not auto-update submodules or copy code without checking the GPL-3.0 / AGPL-3.0 licensing implications.
