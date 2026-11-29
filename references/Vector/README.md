# Vector Framework Reference

Vector is the framework host/runtime that loads Xposed modules. It supports both legacy Xposed modules and the modern libxposed module/service APIs. CuM targets modern libxposed API 102; there is no separate Vector-specific module-development API.

## Upstream

- Framework source: https://github.com/JingMatrix/Vector
- Local pinned source: `references/Vector/framework/`
- Pinned framework commit: `6f6b976e3315c158d501f743c3c609e80cae7ec8`
- Releases: https://github.com/JingMatrix/Vector/releases
- Troubleshooting: https://github.com/JingMatrix/Vector/issues/123

## How Vector integrates libxposed

The framework root `.gitmodules` has two separate submodules:

- `xposed/libxposed` → https://github.com/JingMatrix/libxposed-api.git
- `services/libxposed` → https://github.com/JingMatrix/libxposed-service.git

At the pinned Vector framework commit, their exact gitlink revisions are:

- Module API: `39cac0845771547c9c67a3e3ce255af110a54a0e`
- Service API: `3318940876192e29cf6ab07637e899e22a87ebf0`

Those commits are checked out as CuM's sibling references at `references/libxposed-api/` and `references/libxposed-service/`. Pinning them together preserves the framework's source pairing.

## CuM terminology and configuration

- Call the module interface **libxposed API 102**.
- Call Vector the **framework host**, **framework runtime**, or simply **Vector**.
- CuM dependencies remain `io.github.libxposed:api:102.0.0` (`compileOnly`) and `io.github.libxposed:service:102.0.0` (`implementation`).
- Use the modern entry `io.github.libxposed.api.XposedModule` and `META-INF/xposed/module.prop`.
- Use the special `system` scope for system_server. Do not use the `android` package scope as a synonym for system_server.
- Use module API Javadocs and source for API behavior; this file documents only the host framework.

## Reference checkout behavior

`references/Vector/framework/` contains numerous nested native dependencies (LSPlant, Dobby, fmt, and others). CuM does not need those dependencies for ordinary module development. `bash scripts/bootstrap-references.sh` initializes the direct framework repository only and intentionally does not recursively initialize Vector's nested submodules.
