# AGENTS.md

Instructions for coding agents working in this repository.

## Working style

- Be direct. Skip padded intros, restating the request, and line-by-line code recaps.
- Inspect the existing implementation before changing it. Prefer targeted changes over broad rewrites.
- State what changed, why, tests run, and any unresolved issue.

## Source of truth: design and architecture

Read `docs/PROJECT_DESIGN.md` before making product-level or system-architecture decisions. Read `docs/LSPOSED.md` before changing Xposed/LSPosed entry points, scopes, hook lifecycle, or app/system_server status communication.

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

- Before investigating them, run `bash scripts/bootstrap-references.sh` if either submodule is missing or uninitialized.
- Do not add the reference repositories to the Gradle build or treat them as application dependencies.
- Do not edit files inside a reference submodule during normal CuM work.
- Do not run `git submodule update --remote` automatically. Submodule commits are intentionally pinned by the main repository.
- Only update a submodule pointer when the task explicitly includes reviewing/updating that upstream reference. Inspect the resulting commit and update `docs/PROJECT_DESIGN.md` if the reference's role, license, or compatibility assumptions change.
- Cite the exact upstream repository and source file/path when using a reference to justify an implementation.
- Check the upstream license and notices before copying, adapting, linking, or distributing its code. Current references include GPL-3.0 and AGPL-3.0 projects; do not assume their code can be copied without license consequences.
- Never introduce QuickSwitch as a dependency or required integration path. It is a rejected/unmaintained approach for this project.

For local clones, prefer:

```bash
git clone --recurse-submodules https://github.com/LeHungryBoi/CuM.git
```

For an existing clone, run the bootstrap script above. GitHub Actions checkout steps that need reference source must enable recursive submodules (for example, `submodules: recursive`) or run the bootstrap script explicitly.

## Android engineering

- Respect Android lifecycle, background execution limits, permissions, and API-level differences.
- Treat root, Shizuku, Accessibility, LSPosed/Xposed, hidden APIs, and privileged permissions as separate integration mechanisms. Do not conflate their capabilities.
- Keep `docs/LSPOSED.md` aligned with the actual module API generation, entry point, manifest/scope metadata, startup lifecycle, status handshake, and supported Manager scope labels. Re-check official LSPosed documentation before changing these assumptions.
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
4. Check that submodule pointers, `.gitmodules`, bootstrap instructions, and reference documentation agree. Verify reference freshness against upstream HEAD when asked; a pin is intentionally fixed and must not be called current without checking it.
5. Report exact verification results and remaining limitations.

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
- Put the generated Android `versionName` in every Release title (for example, `CuM POC Preview v0.1.25 - <branch>`) and in the APK asset filename (for example, `CuM-v0.1.25.apk`). Keep the branch name in the title/notes, preserve the rolling branch tag, and verify both the exact Release title and versioned APK asset before reporting success.
- For rolling branch Releases with a stable tag, document that Obtainium must use the Release title as its version string and include Pre-releases; an APK filename filter, when used, must match the versioned `CuM-v<version>.apk` asset.
- When copying the workflow into a project, adjust its Gradle tasks, APK output path, and signing configuration. Do not add a hardcoded default-branch name; read the configured default branch from GitHub repository metadata (for example, `gh api "repos/$GITHUB_REPOSITORY" --jq '.default_branch'`). Keep Releases mutable because the workflow moves tags and deletes/recreates Releases. Read `docs/RELEASE_WORKFLOW.md` and `docs/RELEASE_SIGNING.md`.

### Current POC-stage publishing exception

- While CuM is an unsigned system-hook POC, CI builds debug APKs and publishes only non-default-branch rolling Pre-releases.
- The configured default branch still runs validation builds but must not publish a debug-signed APK to the stable `latest` Release.
- This exception remains until release signing is configured and the user explicitly moves the project into stable distribution. At that point, restore the normal stable/preview release contract above.

## Automatic Android versioning

- Every debug/release APK built by CI must receive an automatic Android `versionCode` equal to `github.run_number`.
- `github.run_number` is shared across branches for this workflow; do not create per-branch counters or reset it. Branch-specific Release tags keep APK downloads separate.
- Set `versionName` to `APP_VERSION_BASE.<patch>`, where `patch = github.run_number - APP_VERSION_RUN_START`. The run number configured as `APP_VERSION_RUN_START` produces patch `.0`.
- Pass both values to Gradle as `-PappVersionCode` and `-PappVersionName`; the app module's `defaultConfig` must consume those properties. Keep the version base and start run in the workflow configuration.
- Never reset the workflow run counter or reuse/decrease an Android `versionCode`. When starting a new visible version series, update `APP_VERSION_BASE` and set `APP_VERSION_RUN_START` to the next unused workflow run number.
- Enable generated `BuildConfig` if needed and show `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE` somewhere user-accessible, normally Settings or About. Do not hardcode a displayed version string.
- Read `docs/RELEASE_WORKFLOW.md` for the version formula and Gradle configuration example.
