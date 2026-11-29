# AGENTS.md

Instructions for coding agents working in this repository.

## Working style

- Be direct. Skip padded intros, restating the request, and line-by-line code recaps.
- Inspect the existing implementation before changing it. Prefer targeted changes over broad rewrites.
- State what changed, why, tests run, and any unresolved issue.

## Code organization

- Prefer cohesive, single-responsibility modules with clear boundaries and minimal coupling.
- Keep functions small and focused. Extract helpers when logic starts mixing responsibilities.
- Separate UI, domain logic, persistence, platform integration, and background work.
- Avoid unnecessary frameworks, dependencies, abstractions, and configuration.
- Keep file names and APIs descriptive; avoid generic dumping-ground files.

## File size

- Aim for source files under 500 lines.
- Treat 1,000 lines as a soft ceiling, except generated code and fixtures.
- Split files by responsibility before they become difficult to review.

## Architecture documentation

- Keep `ARCHITECTURE.md` current at the end of every completed task.
- Describe the current system, module responsibilities, data flow, and important decisions.
- Do not turn it into a changelog, dated history, or list of past edits. Update existing sections in place.
- Keep stable contracts, state models, and platform behavior notes in `docs/` when that helps contributors work without reading every implementation file.

## Android engineering

- Respect Android lifecycle, background execution limits, permissions, and API-level differences.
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

## Before finishing

1. Review the diff for unrelated or generated changes.
2. Run the most relevant unit tests and build tasks available.
3. Update `ARCHITECTURE.md` and related docs to match the resulting code.
4. Report exact verification results and remaining limitations.

## Branches and rolling GitHub Releases

- Identify the repository's configured **default branch** from GitHub/repository settings. Never assume it is named `main` or `master`.
- Do feature work, substantial fixes, and risky refactors on focused branches, not directly on the default branch.
- Every successful push to the default branch refreshes the single stable GitHub Release at tag `latest`. It must not be marked Pre-release.
- Every successful push to a non-default branch refreshes that branch's own **Pre-release** with its APK. Use a valid branch-specific rolling tag containing a readable branch slug and a hash of the full branch name; include the full branch name in the Release title and notes.
- Update only the Release for the branch being built. Never delete or overwrite another branch's Pre-release. The stable `latest` Release and any number of branch Pre-releases may coexist.
- Pull requests run tests/build validation only and must not publish Release assets. Open completed feature PRs against the repository's configured default branch. Merging causes a default-branch push, which refreshes `latest`.
- Serialize publishing runs for the same branch because they update the same rolling tag; different branches may publish independently. Pull request validation uses separate concurrency groups.
- Do not create permanent version tags or separate Releases for individual commits. Do not upload user-facing APKs as Actions Artifacts.
- Give the user the direct GitHub Release download URL, not an Actions Artifact URL. Actions runs remain useful for logs and verification.
- When copying the workflow into a project, adjust its Gradle tasks, APK output path, and signing configuration. Do not add a hardcoded default-branch name; read the configured default branch from GitHub repository metadata (for example, `gh api "repos/$GITHUB_REPOSITORY" --jq '.default_branch'`). Keep Releases mutable because the workflow moves tags and deletes/recreates Releases. Read `docs/RELEASE_WORKFLOW.md` and `docs/RELEASE_SIGNING.md`.

## Automatic Android versioning

- Every debug/release APK built by CI must receive an automatic Android `versionCode` equal to `github.run_number`.
- `github.run_number` is shared across branches for this workflow; do not create per-branch counters or reset it. Branch-specific Release tags keep APK downloads separate.
- Set `versionName` to `APP_VERSION_BASE.<patch>`, where `patch = github.run_number - APP_VERSION_RUN_START`. The run number configured as `APP_VERSION_RUN_START` produces patch `.0`.
- Pass both values to Gradle as `-PappVersionCode` and `-PappVersionName`; the app module's `defaultConfig` must consume those properties. Keep the version base and start run in the workflow configuration.
- Never reset the workflow run counter or reuse/decrease an Android `versionCode`. When starting a new visible version series, update `APP_VERSION_BASE` and set `APP_VERSION_RUN_START` to the next unused workflow run number.
- Enable generated `BuildConfig` if needed and show `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE` somewhere user-accessible, normally Settings or About. Do not hardcode a displayed version string.
- Read `docs/RELEASE_WORKFLOW.md` for the version formula and Gradle configuration example.
