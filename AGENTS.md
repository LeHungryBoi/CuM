# AGENTS.md

Instructions for coding agents working in this repository.

## Working style

- Be direct. Skip padded intros, restating the request, and line-by-line code recaps.
- Inspect the existing implementation before changing it. Prefer targeted changes over broad rewrites.
- State what changed, why, tests run, and any unresolved issue.

## Source of truth: design and architecture

Read `docs/PROJECT_DESIGN.md` before making product-level or system-architecture decisions.

These documents have different responsibilities:

- `docs/PROJECT_DESIGN.md` is the central source of truth for intended product behavior, confirmed design decisions, current direction, constraints, and open questions.
- `ARCHITECTURE.md` describes what is actually implemented in this repository: current modules, responsibilities, data/control flow, and runtime behavior.
- `README.md` provides project orientation and setup instructions. Link to the design document instead of duplicating it.

### Mandatory project-design maintenance

- Keep `docs/PROJECT_DESIGN.md` up to date throughout the project.
- When the user confirms a feature's final form or explicitly chooses a design, update the relevant section of `docs/PROJECT_DESIGN.md` in the same change/PR. Record the accepted behavior, important constraints, and any relevant interface or module boundary.
- Use the document's decision labels: `LOCKED`, `DIRECTION`, `OPEN`, `DEFERRED`, and `REJECTED`.
- Do not promote an agent suggestion, prototype, guess, or unverified technical assumption to `LOCKED` without explicit user confirmation.
- When a decision changes, update the existing section and remove stale contradictory guidance. Do not append a dated changelog.
- Keep unresolved details under `OPEN` or `DIRECTION`; do not silently fill gaps with assumptions.
- At the end of every completed feature task, check whether the task changed the intended product behavior or a design decision. Update the central design document when it did.
- If implementation changes but the product design does not, update `ARCHITECTURE.md` and relevant technical docs without falsely changing the design decision.
- If the user changes an accepted product decision, update the design document even when the current implementation has not caught up yet. Make that implementation gap explicit.

## Code organization

- Prefer cohesive, single-responsibility modules with clear boundaries and minimal coupling.
- Keep functions small and focused. Extract helpers when logic starts mixing responsibilities.
- Separate UI, domain logic, persistence, platform integration, and background work.
- Keep Paged-Wallpaper configuration, assets, and backup/restore data isolated from generic Launcher settings and persistence.
- Avoid unnecessary frameworks, dependencies, abstractions, and configuration.
- Keep file names and APIs descriptive; avoid generic dumping-ground files.

## File size

- Aim for source files under 500 lines.
- Treat 1,000 lines as a soft ceiling, except generated code and fixtures.
- Split files by responsibility before they become difficult to review.

## External reference repositories

The repositories under `references/` are Git submodules used as read-only research material, not runtime dependencies.

- Read `references/README.md` before any libxposed/Vector/Xposed implementation task. It is the source map and tells you which repository and files own the behavior.
- Run `bash scripts/bootstrap-references.sh` when a reference submodule is missing or uninitialized. It initializes CuM's direct references only; do not recursively initialize Vector's nested native dependencies.
- Do not add reference repositories to the Gradle build or treat them as runtime dependencies.
- Keep upstream submodules read-only. Adapt or copy reusable implementations into CuM's own source tree; never edit the reference checkout itself.
- Do not run `git submodule update --remote` automatically. Pins are deliberate and reproducible.
- Cite the upstream repository, pinned commit, and exact source file/path when using a reference.
- `references/README.md` is the source-code map. `references/Vector/README.md` describes the framework host; it is not a module API specification.
- The user explicitly authorizes direct reuse of open-source source code in CuM. Do not invent a replacement when a pinned example already implements the requested behavior.
- Never introduce QuickSwitch as a dependency or required integration path. It is a rejected/unmaintained approach for this project.

For local clones, use a normal clone and initialize CuM's direct references:

```bash
git clone https://github.com/LeHungryBoi/CuM.git
cd CuM
bash scripts/bootstrap-references.sh
```

Do not use recursive submodule checkout: it would also fetch Vector's unrelated nested native dependencies. CI should check out the root repository normally and run the same bootstrap script.

## Mandatory reference-first workflow for framework and hook work

For every task involving libxposed, Vector, LSPosed, Xposed hooks, system_server, SystemUI, input interception, module/service communication, or module packaging:

1. Read `references/README.md` first and identify which source repository owns the behavior being changed.
2. Read the actual implementation from the pinned reference checkout. Do not stop at a README summary or a similarly named class.
3. For module lifecycle, hooks, priorities, exceptions, invokers, API-version changes, and hot reload, use `references/libxposed-api/` and its Javadoc. Do not infer module API behavior from Vector framework internals.
4. For XposedService, dynamic scope requests, RemotePreferences, RemoteFiles, framework identity/capabilities, and Direct Boot, use `references/libxposed-service/` and its Javadoc.
5. For a known-good module layout, ProGuard rules, entry registration, metadata, and Java/Kotlin API usage, inspect `references/libxposed-example/`.
6. For host-framework integration and exact dependency commits, inspect `references/Vector/framework/README.md` and `references/Vector/framework/.gitmodules`. Vector is the framework host, not a separate module-development API.
7. For advanced API-102 system input interception examples, inspect the full relevant XGesture call path. EdgeX is legacy-API reference material and may only be used to understand Android hook targets/algorithms, not as an API implementation template.
8. Only diverge from a working reference when a concrete CuM requirement, API contract, or target-ROM behavior requires it. State the evidence and smallest necessary adaptation.
9. Add focused tests, run the relevant build, inspect the final diff, and update `ARCHITECTURE.md` and the relevant design/reference documents.

Repository size is not a reason to skip inspection. Use repository tree/search to locate the whole call path, then read the implementation and its dependencies before coding.

## API naming and compatibility rules

- CuM targets the modern **libxposed API 102** (`io.github.libxposed.api`) and its companion **libxposed service API** (`io.github.libxposed.service`).
- **Vector is the framework host/runtime.** Never call the module API "Vector API" or "Vector module API", and do not invent Vector-specific module-development documentation.
- Do not use `de.robv.android.xposed`, `XposedBridge`, `XposedHelpers`, legacy entry files, or legacy hook interfaces in CuM's API-102 module.
- For system_server scope, use the special virtual package name `system` in `META-INF/xposed/scope.list` and `XposedService.requestScope()`. The regular `android` package scope is not the system_server scope.
- Keep `minApiVersion=102` and `targetApiVersion=102`. Do not set `autoHotReload=true` until CuM implements and tests `onHotReloading()`, `onHotReloaded()`, and old-hook cleanup.

## Android engineering

- Respect Android lifecycle, background execution limits, permissions, and API-level differences.
- Treat root, Shizuku, Accessibility, LSPosed/Xposed, hidden APIs, and privileged permissions as separate integration mechanisms. Do not conflate their capabilities.
- The libxposed service provider may start before first user unlock. Keep Application initialization and service callbacks Direct-Boot safe; defer credential-protected storage until `UserManager.isUserUnlocked`.
- The app process, `system_server`, and SystemUI have separate class loaders and static state. Never use a static field or permission probe in one process as proof of a hook in another process.
- Do not assume root alone grants a supported way to control real task surfaces, system navigation, or the Recents provider.
- Do not assume an ordinary application overlay is equivalent to a system UI or Recents surface.
- Prefer narrow system-side hooks and keep product behavior/UI in CuM's own process where practical.
- Design IPC around event frequency and lifecycle. Do not stream frame-rate gesture progress through ordinary broadcasts.
- Request special app access through the appropriate Android Settings intent and explain why it is needed before opening Settings.
- Never assume a permission was granted just because a Settings screen was opened. Re-check it when the app resumes.
- Persist the minimum state needed to recover after process death and device reboot.
- Avoid duplicate work, accidental loops, and repeated destructive actions.
- Add focused unit tests for deterministic logic. Do not claim a build or device test passed unless it was actually run.
- Do not run `installDebug` or issue device commands unless a connected test device is available and the task calls for it.

## Security

- Never commit passwords, API tokens, private signing keys, keystores, or machine-specific files.
- Do not print secrets in logs or summaries.
- Keep release signing stable across versions. Read `docs/RELEASE_SIGNING.md`.
- Preserve upstream copyright notices and license files when code reuse is approved.

## Before finishing

1. Review the diff for unrelated or generated changes.
2. Run the most relevant unit tests and build tasks available.
3. Update `ARCHITECTURE.md` to match the implementation and `docs/PROJECT_DESIGN.md` to match any confirmed design decision or changed direction.
4. Check that submodule pointers, `.gitmodules`, bootstrap instructions, and reference documentation agree.
5. For libxposed/Vector changes, use `references/README.md`; keep the libxposed API/service dependencies and `META-INF/xposed/module.prop` aligned. Use the special `system` scope for system_server, not the regular `android` package scope. Consult `docs/VECTOR_DEVICE_VALIDATION.md` before claiming device verification.
6. Never claim system_server or SystemUI hooks are device-verified unless the exact target device/ROM passed the on-device checklist.
7. Report exact verification results and remaining limitations.

## Branches and per-commit GitHub Releases

- Identify the repository's configured **default branch** from GitHub/repository settings. Never assume it is named `main` or `master`.
- Every successful `push` commit build in `.github/workflows/android-build.yml` must create a **new** GitHub Release with a unique version tag (for example `v<versionName>` on the default branch, or `v<versionName>-<branch-slug>-<short-sha>` as a Pre-release on non-default branches) so Obtainium and release clients detect each new build.
- Do not overwrite or recreate a single `latest` tag in place.
- Pull requests run tests/build validation only and must not publish Release assets.
- A separate workflow (`.github/workflows/cleanup-releases.yml`) runs after release builds and deletes old releases and their tags, keeping only the newest 3 published releases.
- Do not upload user-facing APKs as Actions Artifacts; attach the signed APK to the GitHub Release. Read `docs/RELEASE_WORKFLOW.md` and `docs/RELEASE_SIGNING.md`.

## Automatic Android versioning

- Every debug/release APK built by CI must receive an automatic Android `versionCode` equal to `github.run_number`.
- `github.run_number` is shared across branches for this workflow; do not create per-branch counters or reset it. Branch-specific Release tags keep APK downloads separate.
- Set `versionName` to `APP_VERSION_BASE.<patch>`, where `patch = github.run_number - APP_VERSION_RUN_START`. The run number configured as `APP_VERSION_RUN_START` produces patch `.0`.
- Pass both values to Gradle as `-PappVersionCode` and `-PappVersionName`; the app module's `defaultConfig` must consume those properties. Keep the version base and start run in the workflow configuration.
- Never reset the workflow run counter or reuse/decrease an Android `versionCode`. When starting a new visible version series, update `APP_VERSION_BASE` and set `APP_VERSION_RUN_START` to the next unused workflow run number.
- Enable generated `BuildConfig` if needed and show `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE` somewhere user-accessible, normally Settings or About. Do not hardcode a displayed version string.
- Read `docs/RELEASE_WORKFLOW.md` for the version formula and Gradle configuration example.
