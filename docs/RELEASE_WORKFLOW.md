# Branch, rolling-release, and versioning workflow

This template uses GitHub Releases as the normal APK download surface. Actions runs are for build status and logs; do not make users download APKs from workflow Artifacts.

## CuM POC-stage exception

The current `.github/workflows/build.yml` is intentionally a POC workflow rather than the final signed-release workflow:

- Non-default branches publish their own rolling **Pre-release** containing a debug-signed APK.
- Pull requests run validation only and do not publish.
- The configured default branch runs validation but does not publish the stable `latest` slot while the APK is debug-signed.
- Debug signatures can differ between CI runners, so a later POC preview may require uninstalling the previously installed build before installing the new one.

When release signing is configured and the user approves stable distribution, replace this temporary exception with the normal signed stable/preview workflow described below.

## Branch lifecycle

1. Read the repository's configured **default branch**. It may be named `main`, `master`, or something else; the workflow must read it from GitHub repository metadata rather than hardcode a name.
2. Keep the default branch as the integration branch. Create a focused feature/fix branch for each substantial unit of work.
3. Push useful checkpoints to the feature branch. Every successful push builds the APK and refreshes that branch's own Pre-release.
4. Each non-default branch has a separate rolling Release slot. Publishing one branch never replaces or deletes another branch's APK.
5. Pull requests run tests and build validation only. They do not publish Releases.
6. When feature work is complete and verified, open a PR into the configured default branch. Merge it. The resulting push to the default branch refreshes the stable `latest` Release.
7. The stable `latest` Release and all active branch Pre-releases can coexist. A branch's Pre-release remains until the same branch publishes again.

## Release slots

| Source ref | Tag | GitHub Release type | Behavior |
|---|---|---|---|
| Repository default branch | `latest` | Stable Release | Replaced on every successful default-branch push |
| Any non-default branch | `preview-<branch-slug>-<branch-hash>` | **Pre-release** | One slot per branch; replaced only by a successful push to that branch |
| Pull request | None | No Release | Tests and build validation only |

The workflow queries GitHub repository metadata for the configured default branch. It must not compare the branch name to a literal `main`.

Publishing runs for the same branch share a concurrency group because they update the same tag. Different branches use independent groups and can publish concurrently. PR validation uses separate concurrency groups.

## What each successful publish does

1. Build and test the commit. A failed build must not modify either Release.
2. Select `latest` for the default branch or a branch-specific preview tag for any other branch. The tag is `preview-`, followed by a lowercase branch-name slug (non-alphanumeric runs become `-`, truncated to 40 characters), and a 12-character SHA-256 prefix of the full branch name. The hash prevents branch names that normalize to the same slug from colliding.
3. Move the selected tag to the exact commit being published.
4. Delete the existing Release for that tag **without deleting the slot tag**.
5. Recreate the Release with the correct stable/Pre-release status and upload the new APK.
6. Verify that the tag points to the current commit, the Release has the expected Pre-release state, and the APK asset exists.

Each Release title starts with the app version (for example, `CuM POC Preview v0.1.25 - poc/system-server-edge-gesture`), and its APK asset is named `CuM-v<version>.apk` (for example, `CuM-v0.1.25.apk`). The notes also contain the version, Android versionCode, full source branch name, commit SHA, and workflow run number. The APK filename and title must both be verified during publishing so update clients can identify a new build. Recreating a Release resets its publication timestamp. Moving the tag also makes the GitHub source-code archives correspond to the same commit as the APK. The tag-based page and APK download URLs remain stable. There can be a short interval during publication when that branch's Release/asset URL is unavailable between deletion and recreation.

The workflow deliberately keeps one stable Release slot and one rolling preview slot per non-default branch, rather than a permanent Release for every commit. Keep repository Releases mutable; immutable Releases prevent this workflow from moving tags and deleting/recreating Releases. When migrating from the old shared `preview` tag, remove that legacy Release/tag once manually; the new workflow does not delete other branches' Releases.

## Download links

Stable APK (replace `<version>` with the generated Android version name):

```text
https://github.com/OWNER/REPOSITORY/releases/download/latest/CuM-v<version>.apk
```

Feature preview APK (replace `<branch-tag>` with the branch's tag and `<version>` with the generated Android version name):

```text
https://github.com/OWNER/REPOSITORY/releases/download/<branch-tag>/CuM-v<version>.apk
```

Use the direct link printed in the successful Actions run summary. Do not substitute an Actions Artifact URL.

## Obtainium configuration

CuM's POC preview uses one rolling GitHub Release tag per branch. The tag is intentionally stable while the release is replaced, so configure Obtainium's GitHub source to use the **release title as the version string**. Also enable **include pre-releases**, because these development APKs are published as GitHub Pre-releases.

Release titles begin with `CuM POC Preview v<version>`, and the single APK asset is named `CuM-v<version>.apk`. If an APK filename filter is configured, use:

```regex
^CuM-v.*\.apk$
```

The release title version matches the APK's Android `versionName` (ignoring the cosmetic leading `v` in the title). Obtainium documents the GitHub release-title option in its [App Sources guide](https://wiki.obtainium.imranr.dev/sources/).

## Automatic Android versioning

The example workflow gives every debug and release APK an automatic version:

- Android `versionCode` is `github.run_number`, the workflow-wide run sequence used by all branches. New workflow runs receive increasing numbers; re-running the same workflow run keeps its number. Android uses this internal number to decide whether an installed app can be updated. Never reset it.
- Android `versionName` is `APP_VERSION_BASE.<patch>`, where `patch = github.run_number - APP_VERSION_RUN_START`. The configured start run produces `.0`.
- The workflow passes the values to Gradle as `-PappVersionCode` and `-PappVersionName`. The app module's `defaultConfig` must use these properties.
- The template defaults to `APP_VERSION_BASE=1.0` and `APP_VERSION_RUN_START=1`: run 1 produces **1.0.0 (versionCode 1)**, run 2 produces **1.0.1 (versionCode 2)**, and so on.
- `github.run_number` is shared by runs of this workflow across all branches. Thus each APK's `versionCode` is globally increasing for this workflow, and its displayed patch component is derived from that same run number. Branches do not have separate counters; a branch's version may skip numbers when other branches or PRs build. This does not mix up APK downloads because each branch has its own Release/tag.
- To start a new visible series, such as `1.1.0`, change the base to `1.1` and set the start to the next unused workflow run number. Do not reset the Actions run counter or Android `versionCode`.
- The run counter advances for PR validation and manual runs too. Therefore visible patch numbers can have gaps; this is expected and preserves an exact link between each APK and its CI run.

For a Gradle Kotlin DSL app module, use this pattern:

```kotlin
val ciVersionCode = providers.gradleProperty("appVersionCode").orNull?.toIntOrNull() ?: 1
val ciVersionName = providers.gradleProperty("appVersionName").orNull ?: "1.0.0"

android {
    buildFeatures {
        buildConfig = true
    }
    defaultConfig {
        versionCode = ciVersionCode
        versionName = ciVersionName
    }
}
```

If the app displays its version in Settings or About, read the generated values rather than hardcoding text:

```kotlin
Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
```

## Rules for agents

- Do not create permanent version tags or separate Releases for individual commits.
- Do not publish PR builds or upload user-facing APKs as Actions Artifacts.
- Do not use a single preview tag for all branches. Each non-default branch must update only its own Pre-release and leave other branches' Releases intact.
- Do not merge incomplete work just to update `latest`.
- Verify the build, tag SHA, Release type, and APK asset before reporting a download link.
- Preserve the same signing certificate across releases so installed APKs can be updated in place.
