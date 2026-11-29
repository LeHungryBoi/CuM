# Vector integration and troubleshooting

CuM targets **Vector by JingMatrix** through its modern **libxposed API**, not the legacy `de.robv.android.xposed` compatibility API.

**Integration:** libxposed API 101 module contract, compiled against API 102.0.0  
**Required scope:** `system` (System Framework / system_server)  
**Device target:** OnePlus Ace 6T / DerpFest Android 17

## What CuM ships

- Dependency: `compileOnly("io.github.libxposed:api:102.0.0")`.
- Entry list: `META-INF/xposed/java_init.list`.
- Entry class: `com.lehungryboi.cum.hook.MainHook`, extending `XposedModule`.
- Module metadata: `META-INF/xposed/module.prop`.
- Scope list: `META-INF/xposed/scope.list`, containing `system`.
- Lifecycle callback: `onSystemServerStarting(SystemServerStartingParam)`.
- Hooks: modern `XposedInterface.hook(Executable).intercept { ... }` chains.

CuM targets API 101 because it only uses the modern lifecycle and hook API; it is compiled against API 102.0.0. API 102 hot-reload features are not required. No `de.robv.android.xposed` classes or legacy `xposed_init` metadata are used.

## Configure Vector

1. Install and activate Vector using its supported Zygisk/root setup.
2. Install the CuM APK.
3. Open Vector Manager and enable CuM.
4. In CuM's scope selection, select **System Framework**. The modern scope identifier is `system`.
5. Do not select the separate `android` package / system UI process instead.
6. Reboot after enabling the module or changing its scope.
7. Open CuM and tap **Check Vector connection**.

The module uses a static scope in `META-INF/xposed/scope.list`; it does not use the legacy manifest key `xposedscope=android`.

## Startup lifecycle

Vector's modern libxposed contract has a dedicated `onSystemServerStarting()` callback. CuM uses the class loader supplied by that callback to resolve `InputManagerService`. It no longer guesses system_server by matching legacy package/process aliases.

1. `onModuleLoaded()` logs the process and framework/API versions.
2. `onSystemServerStarting()` is dispatched by Vector for the `system` scope.
3. CuM hooks `InputManagerService.filterInputEvent`, `start()`, and `setInputFilter()` using modern interceptor chains.
4. Each hooked method calls `chain.proceed()`; the observer does not replace the original method result or consume the original input event.
5. After `InputManagerService.start()` finishes, CuM obtains the system context, registers its command receiver, and reports readiness to the app.

## Diagnostics

Filter Vector's module logs for `CuM`. Expected progression:

| Log | Meaning |
| --- | --- |
| `Module loaded in ...; framework=...` | Vector loaded the modern entry class in a scoped process. |
| `Vector dispatched onSystemServerStarting` | The dedicated system-server callback ran. |
| `Hooked InputManagerService.filterInputEvent.` | The input hook registered. |
| `System-framework hooks installed; waiting for InputManagerService.start().` | Hook registration completed; service initialization is pending. |
| `InputManagerService is ready.` | CuM obtained the system context and registered its app command/status bridge. |

Interpret the first missing step:

- **No CuM logs:** check Vector activation, the CuM module switch, the `system` scope, and reboot state.
- **Module-loaded log but no system-server callback:** verify scope is `system`, not `android` or a regular app package; collect Vector's loading errors.
- **System-server callback followed by hook error:** inspect the full exception; hidden class names or method signatures may differ on this ROM.
- **Hooks install but app never reports ready:** inspect the `InputManagerService.start()` callback and `attachSystemServer()` error.
- **App reports ready but observer activation fails:** inspect the input-filter or overlay error returned by CuM.
- **Test card appears but does not update:** the command bridge works, but the input-filter path is not delivering MotionEvents.

A successful handshake proves that CuM attached to system_server and registered its bridge. It does not prove that touch events reach the gesture observer.

## Recovery

The POC starts disarmed after every system-server restart. If the overlay or input path behaves incorrectly:

1. Disable CuM in Vector Manager.
2. Reboot.
3. Re-open CuM only after the device has restarted.

## Upstream references

- [Vector by JingMatrix](https://github.com/JingMatrix/Vector): current Zygisk/ART hooking framework.
- [Vector 2.2 changelog](https://github.com/JingMatrix/Vector/blob/master/zygisk/changelog.md): libxposed API 102 integration.
- [JingMatrix libxposed API](https://github.com/JingMatrix/libxposed-api): API sources and integration notes.
- [Modern libxposed example](https://github.com/libxposed/example): entry classes, `META-INF/xposed` metadata, and interceptor examples.

EdgeX and XGesture remain separate read-only research references, not runtime dependencies.
