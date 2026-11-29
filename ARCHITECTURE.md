# Architecture

> Maintain this as a description of the current implementation, not a changelog.

## Overview

This repository is a reusable Android project template maintained with coding agents. It contains agent guidance, architecture and release documentation, and an example GitHub Actions workflow; it does not contain an Android application module. Projects created from the template copy and configure the example workflow after adding their Gradle app.

## Module map

```text
.
├── .github/workflows/android-build.yml.example
├── docs/           # Project setup, release, signing, and versioning guidance
├── AGENTS.md       # Coding-agent conventions
├── ARCHITECTURE.md # Template architecture and CI behavior
└── README.md       # Template usage
```

Projects created from this template should replace this map with their actual module and package layout.

## Core components

- `AGENTS.md` defines repository-wide engineering, Android, release, and versioning conventions for coding agents.
- `docs/` describes project setup, release signing, and the stable release/versioning contract.
- `.github/workflows/android-build.yml.example` is the CI template. It tests and builds APKs, assigns CI-provided Android versions, and publishes them to GitHub Releases.

## Data and control flow

On pushes, the example workflow runs unit tests, restores the release keystore from GitHub Actions secrets, builds a signed APK, and publishes it to a rolling Release. Pull requests run tests and build validation without publishing. The workflow queries GitHub for the configured default branch; it sends that branch to the stable `latest` Release and each other branch to its own Pre-release.

## Persistence and lifecycle

Not applicable to the template itself because it has no Android app or runtime state. Projects created from it should document their persistence and lifecycle behavior here.

## Important decisions

- Releases are the user-facing APK download surface; Actions artifacts are not used for distribution.
- Each non-default branch has a separate rolling Pre-release identified by a branch slug and full-branch-name hash, so concurrent feature branches do not overwrite each other's APKs.
- Android `versionCode` uses the workflow's monotonically increasing run number. `versionName` uses a configurable base and run offset; starting a new visible series never resets `versionCode`.
