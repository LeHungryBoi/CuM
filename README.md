# Android Agent Template

A small, reusable starting point for Android projects maintained with coding agents.

## Use

First enable **Settings → General → Template repository** for this repository. Then create new repositories with GitHub's **Use this template** button. Keep `AGENTS.md` and `ARCHITECTURE.md` at the repository root.

Copy `.github/workflows/android-build.yml.example` to `.github/workflows/build.yml` after adding an Android Gradle project. Then configure the Gradle signing setup and adjust the tasks and APK output path. The workflow automatically assigns Android version numbers and maintains one stable `latest` Release for the repository's default branch plus a separate rolling Pre-release for each other branch. See `docs/RELEASE_WORKFLOW.md` for the exact behavior and Gradle setup.

## Included

- Agent instructions focused on small modules, tests, and current-state architecture docs.
- An architecture document structure.
- An example GitHub Actions workflow using JDK 21 and Gradle 9.9.3, with automatic Android versioning and rolling Releases.
- A stable APK Release for the configured default branch and a separate rolling Pre-release APK for each feature branch.
- A branch, release, and versioning guide for coding agents.
- Release-signing guidance. Never commit a private release keystore.
