# Vector & libxposed Framework Reference

This is CuM's maintained reference index for **Vector by JingMatrix** and the modern **libxposed API**. It is documentation, not a vendored copy or Git submodule. The Vector repository contains numerous native and nested submodules; CuM only needs the authoritative framework/API documentation and a pinned record of how its example projects differ.

## Authoritative upstream sources

| Subject | Upstream source | What CuM uses it for |
|---|---|---|
| Vector framework | https://github.com/JingMatrix/Vector | Framework releases, supported Android versions, installation, troubleshooting, and framework-specific API support |
| Vector releases | https://github.com/JingMatrix/Vector/releases | Stable and canary builds; always verify the release notes for manager/daemon compatibility |
| Vector troubleshooting | https://github.com/JingMatrix/Vector/issues/123 | Framework-side diagnostic guide linked by Vector |
| libxposed module API | https://github.com/JingMatrix/libxposed-api | Modern module API source and integration requirements |
| libxposed API Javadoc | https://libxposed.github.io/api/ | Runtime API contract and version-specific behavior |
| libxposed service | https://github.com/JingMatrix/libxposed-service | Framework-to-module-app binder and RemotePreferences bridge |
| libxposed service Javadoc | https://libxposed.github.io/service/ | Service API contract |
| Modern module guide | https://github.com/LSPosed/LSPosed/wiki/Develop-Xposed-Modules-Using-Modern-Xposed-API | Module entry point, metadata, lifecycle callbacks, and modern hooking examples |
| Legacy API reference | https://api.xposed.info/ | Legacy API only; do not use it as the implementation contract for CuM |

Vector's own README says its modern API is supplied through two source submodules: the module API under `xposed/` and the service API under `services/`. It recommends matching the commits included by the framework when building against Vector's source. CuM does not clone the entire framework as a submodule because that would pull in its native build tree and many unrelated nested dependencies.

## CuM compatibility baseline

**Current target: Vector 2.2 or newer, libxposed API 102, libxposed service 102, Android 17 compileSdk 37.**

| Component | CuM integration |
|---|---|
| Vector framework | 2.2+ |
| `io.github.libxposed:api` | 102.0.0, `compileOnly` |
| `io.github.libxposed:service` | 102.0.0, `implementation` |
| `META-INF/xposed/module.prop` | `minApiVersion=102`, `targetApiVersion=102` |
| Android compile SDK | 37 (required by libxposed service 102 AAR metadata) |
| Entry point | `com.example.xposed.CumXposedModule` |
| Required scopes | `android`, `com.android.systemui`, `com.aistudio.cumlauncher.vkmqrx` |

Vector 2.2 introduced libxposed API 102. The API 102 service AAR requires consumers to compile against Android API 37 or newer; CuM sets `compileSdk = 37` while keeping `targetSdk = 36` for now, so this build-tool requirement does not silently opt the app into Android 17 runtime behavior. API 102 adds module hot-reload facilities and changes the compatibility boundary: modules targeting API 102 or newer must not call legacy `de.robv.android.xposed` APIs. CuM uses `io.github.libxposed.api.XposedModule` and does not call the legacy API.

CuM deliberately does **not** set `autoHotReload=true` yet. API 102 hot reload requires correct `onHotReloading` / `onHotReloaded` handling and hook reinstallation. Advertising that capability before CuM implements and tests it would create another fake green checkmark.

The separate-manager upgrade note in Vector 2.2's release notes matters: when the manager was installed as a separate app, Vector says to uninstall the old 2.1 manager before updating to the 2.2 daemon. A parasitic/integrated manager does not require that step. Follow the exact release notes for the installed build.

## What the two existing reference projects actually prove

They are useful references, but they are not interchangeable:

| Reference | Pinned CuM submodule / upstream | Hook API | Evidence and limits |
|---|---|---|---|
| EdgeX | `references/EdgeX`, https://github.com/fcmfcm1999/EdgeX | Legacy `de.robv.android.xposed` API (declares API 82+) | Its README records a Vector 2.0 + Android 16 emulator test. This proves a legacy-API module path worked in that environment; it does not validate CuM's modern API 102 service bridge. |
| XGesture | `references/XGesture`, https://github.com/qpst4/XGesture | Modern `io.github.libxposed` API 102 | The CuM-pinned submodule commit (`d5781e6`) already uses API 102 for the module and service dependencies; current upstream main also declares min/target API 102 and enters through `SlideIndexLibXposedModule : XposedModule()`. This is the closer code-level reference for CuM's modern module lifecycle. |

Useful read-only source locations:

- EdgeX: `app/build.gradle.kts` (legacy API dependency), `app/src/main/java/com/fan/edgex/hook/MainHook.kt`, and `README.md` (environment test matrix).
- XGesture: `gradle/libs.versions.toml`, `app/src/main/resources/META-INF/xposed/module.prop`, `app/src/main/java/com/slideindex/app/xposed/SlideIndexLibXposedModule.kt`, and `app/proguard-rules.pro`.

**Do not copy code from these projects into CuM as a shortcut.** EdgeX is GPL-3.0 and XGesture is AGPL-3.0. Their source is for architectural comparison; review the actual licenses and obligations before any code reuse. Vector is GPL-3.0. The libxposed API and service libraries are Apache-2.0.

## Integration rules for CuM

1. Use the modern `io.github.libxposed.api` module API and matching `io.github.libxposed.service` dependency. Do not mix in legacy `XposedBridge` / `XposedHelpers` calls.
2. Keep `minApiVersion`, `targetApiVersion`, Gradle API dependency versions, and the documented Vector baseline aligned.
3. Keep `java_init.list`, `module.prop`, and the configured scope list inside the APK. Verify the packaged APK rather than assuming source files were included.
4. Treat each target process separately. The app process, `system_server` (`android`), and `com.android.systemui` have different class loaders and different hook-install results.
5. Use `XposedServiceHelper` only for the app-to-framework service connection. A successful binder connection does **not** prove that a hook in `system_server` or SystemUI was installed. Track `RemotePreferences` readiness independently and retry reads/listener registration if the store is unavailable during early boot.
6. `XposedService` may be delivered before first unlock after reboot. Application startup and listener callbacks must be Direct-Boot safe. Do not read credential-protected preferences until `UserManager.isUserUnlocked` is true.
7. Report SystemUI hook state from the SystemUI process via an explicit heartbeat. A static variable in `system_server` cannot prove that a hook was installed in SystemUI.
8. Do not enable API 102 auto-hot-reload metadata until CuM implements both hot-reload lifecycle callbacks and safely reinstalls its hooks.
9. A successful Gradle build or a self-hook in CuM's own process is not proof of the system-server input hook. Use the device checklist in [VECTOR_DEVICE_VALIDATION.md](../../docs/VECTOR_DEVICE_VALIDATION.md).

## How to update this reference

When Vector or libxposed releases a new API:

- Read the Vector release notes and the exact API/service changelogs.
- Compare the official API Javadocs, especially behavior changes for the module's target API.
- Inspect how XGesture's current upstream entry point and module metadata use that API.
- Update the compatibility baseline here, `gradle/libs.versions.toml`, `module.prop`, `ARCHITECTURE.md`, and the device validation checklist together.
- Do not update the framework/API baseline solely because an unverified canary exists. Build and run CuM on the target device first.
