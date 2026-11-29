# Branch, per-commit release, and cleanup workflow

This repository publishes a **new, uniquely tagged GitHub Release** for every successful branch commit build (so update trackers such as **Obtainium** reliably detect every new build as a new release) and runs a separate **Cleanup workflow** that keeps only the newest 3 releases.

## Active workflows

1. **`.github/workflows/android-build.yml` (`Android Build & Release`)**
   - Triggers on `push` to any branch (`branches: ['**']`), `pull_request`, and `workflow_dispatch`.
   - Runs `gradle :app:testDebugUnitTest`.
   - On `pull_request`: builds a debug APK (`:app:assembleDebug`) for validation only and does not publish a Release.
   - On `push` / `workflow_dispatch`:
     - Signs the release APK using `ANDROID_KEYSTORE_*` secrets if configured, or falls back to `debug.keystore.base64` so builds still produce an installable, consistently signed APK.
     - Builds `:app:assembleRelease` with automatic `versionCode` and `versionName`.
     - Creates a **new** GitHub Release with a unique version tag:
       - Default branch: `v<versionName>` (e.g. `v1.0.0`, `v1.0.1`), marked `--latest` (`prerelease: false`).
       - Non-default branch: `v<versionName>-<branch-slug>-<short-sha>`, marked `--prerelease --latest=false`.
     - Attaches `CuM-v<versionName>.apk`.

2. **`.github/workflows/cleanup-releases.yml` (`Cleanup Old Releases`)**
   - Triggers automatically after `Android Build & Release` completes (`workflow_run`), when a Release is published (`release: [published]`), or manually (`workflow_dispatch`).
   - Lists all non-draft GitHub Releases sorted newest-first, keeps the **newest 3**, and deletes any older Releases along with their Git tags.

## Automatic Android versioning

- Android `versionCode` is `github.run_number` (globally increasing across workflow runs).
- Android `versionName` is `APP_VERSION_BASE.<patch>`, where `patch = github.run_number - APP_VERSION_RUN_START` (defaults to `1.0.0`, `1.0.1`, `1.0.2`, ...).
- Passed to Gradle as `-PappVersionCode` and `-PappVersionName` and consumed by `app/build.gradle.kts` (`BuildConfig.VERSION_NAME` / `BuildConfig.VERSION_CODE`).

## Rules for agents

- Always create a **new** tag and Release per commit build rather than deleting/recreating a single `latest` release in place, so Obtainium and release feeds detect updates reliably.
- Keep `cleanup-releases.yml` configured to retain the newest 3 releases and clean up older releases and their tags.
- Do not publish PR builds or upload user-facing APKs as workflow Artifacts.
- Preserve the same signing certificate across releases so installed APKs can update in place.
