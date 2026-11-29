# Vector + libxposed API 102 Device Validation

This is the acceptance checklist for CuM's modern libxposed API 102 module running inside the Vector framework. It is intentionally separate from ordinary Android unit tests: CI can compile CuM, but it cannot prove that Vector injected the module into the actual `system_server` and SystemUI processes on the target ROM.

## Target device

The first target is the OnePlus Ace 6T running DerpFest Android 17. Record the exact installed build before each test. Do not label the integration verified from screenshots of enabled toggles alone.

## 1. Record the environment

Capture these values with every test report:

- Device model and product codename.
- Android version, SDK level, ROM name/build fingerprint and security patch.
- Root provider (Magisk or KernelSU) and active Zygisk implementation.
- Vector framework version/build and Vector Manager version/build. They may be separate installations.
- CuM version name, version code/build number, and Git commit.
- Whether the scopes below were enabled before the last full reboot.

Use the repository diagnostic collector after reproducing the failure:

```bash
bash scripts/collect-vector-diagnostics.sh
```

The script captures device properties, the installed CuM package details, and both full and filtered logcat output. It does not attempt to guess Vector Manager's package name or claim to read the manager's private database.

## 2. Framework and module preflight

- [ ] Install Vector 2.2 or newer from the official release channel. For a framework-side bug report, use the matching latest Debug build requested by Vector maintainers rather than a random PR artifact.
- [ ] Confirm Magisk/KernelSU and a working Zygisk implementation are enabled.
- [ ] Confirm CuM is enabled as a module in Vector Manager. Installing the APK alone is not enough.
- [ ] Grant these exact scopes:
  - `system` (special virtual package name for system_server)
  - `com.android.systemui`
  - `com.aistudio.cumlauncher.vkmqrx` (CuM's own process)
- [ ] Fully reboot after changing framework version or scopes.
- [ ] Unlock the device, launch CuM, and open Gesture Lab → **Verify Vector**.

**Vector 2.2 manager upgrade:** if the manager was installed as a separate app and the device is being upgraded from Vector 2.1, follow the upstream release note to uninstall the old 2.1 manager before updating the 2.2 daemon. This mismatch can leave a framework installation that looks present but cannot communicate correctly.

## 3. Verify each process boundary separately

The Gesture Lab status card must be read as six independent gates:

| Gate | Expected result | What a failure means |
|---|---|---|
| libxposed service binder | Bound; framework name/version displayed; API 102; all three scopes present | The module app is not communicating with the framework service. Check module enablement, separate Manager/daemon compatibility, and service logs first. |
| CuM self-hook | Active in CuM's own process | CuM's app scope or module entry/loading is wrong. This does not test system_server. |
| system_server probe | Active | The module did not answer the custom permission probe in `system`. Check the special `system` scope, reboot, module-load callback, and hook-install logs. |
| system_server RemotePreferences | Settings loaded and listener active | The XposedService binder may exist while the remote preference store is still unavailable. Check the service logs; CuM retries synchronization and keeps interception disarmed until it succeeds. |
| PointerEventDispatcher | Active | The module reached system_server but did not find/install the input hook on this Android/ROM build. This is a target-class/signature issue, not a service-binder issue. |
| SystemUI heartbeat | Reports the actual `EdgeBackGestureHandler` hook result and whether SystemUI's own RemotePreferences are ready | SystemUI's class or method signatures may differ on this ROM, or that process may not have synchronized settings yet. A service bind or system_server probe cannot stand in for this result. |

The current bridge defers credential-protected local preferences until the first user unlock. A service binder arriving before unlock is expected and must not crash the Application or prevent a later bind/status refresh.

## 4. Run functional probes in increasing risk order

1. Tap **Verify Vector**. Save the full diagnostic summary and all six status rows.
2. Confirm API 102 and all three scopes are displayed.
3. Run **Test Back**, **Test Home**, and **Test Recents** individually. Record whether Android actually performs the requested action, not merely whether the app prints “SUCCESS”.
4. Confirm the SystemUI heartbeat detail says which methods were found or explicitly says that no supported method was found.
5. Only after the probes pass, enable the CuM gesture hook for the current boot. Test left edge, right edge, and bottom edge separately.
6. Confirm the emergency **Disable Hook** control restores normal system navigation.
7. Reboot once more. The hook must return to the disarmed state; manually re-arm only after the framework and scopes have been rechecked.

Keep native navigation enabled until the custom hook has passed the basic functional probes. A broken input hook can make the device unpleasant to use, because apparently even swiping to go home needs a contingency plan.

## 5. Collect logs

For a clean reproduction, start capture before reboot where possible, unlock the device, launch CuM, and run Verify Vector plus the functional probes. Then collect:

```bash
adb logcat -b all -d -v threadtime > vector-logcat-full.txt
grep -Ei 'CuM-Vector|VectorBridgeClient|XposedServiceHelper|XposedService|libxposed|LSPosed|Vector' \
  vector-logcat-full.txt > vector-logcat-filtered.txt
```

Keep the full log. The filtered file is only an index; hook exceptions and framework context may be logged under other tags.

For framework failures, also export the diagnostic log from Vector Manager. CuM logs cannot show failures that occur before the module is injected or before the service provider reaches the app.

## 6. Pass criteria

The integration is **device-verified** only when all of the following are true on the recorded target build:

- Binder is connected and reports API 102.
- Required scopes are present.
- CuM self-hook is active.
- system_server probe, RemotePreferences synchronization, and PointerEventDispatcher hook are active.
- SystemUI reports a fresh heartbeat and its hook result.
- Back/Home/Recents functional tests perform the real system action.
- Gesture interception works and the kill switch restores native navigation.
- Reboot returns the gesture hook to disarmed.

A green CI build, a visible CuM module entry, a bound service, or a self-hook alone is a partial result, not a pass.
