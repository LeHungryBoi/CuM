# Architecture

> Describe what is actually present in this repository, not the complete future product design and not a changelog. See `docs/PROJECT_DESIGN.md` for intended product behavior and accepted design decisions.

## Overview

CuM is currently at the design and feasibility stage. This repository contains project documentation, agent instructions, release/build guidance, a reference-submodule setup, and two pinned external source repositories. It does not yet contain an Android application module, Launcher shell, system hook module, or runtime behavior.

## Repository map

```text
.
├── .github/workflows/
│   └── android-build.yml.example
├── docs/
│   ├── PROJECT_DESIGN.md       # Central product and technical design
│   ├── PROJECT_SETUP.md        # Android project setup guidance
│   ├── RELEASE_SIGNING.md      # Release keystore and signing guidance
│   └── RELEASE_WORKFLOW.md    # Branch, rolling release, and versioning contract
├── references/
│   ├── EdgeX/                  # Pinned Git submodule; read-only source reference
│   └── XGesture/               # Pinned Git submodule; read-only source reference
├── scripts/
│   └── bootstrap-references.sh # Initializes the reference submodules
├── .gitmodules                 # Submodule URLs and checkout configuration
├── AGENTS.md                   # Coding-agent rules and documentation policy
├── ARCHITECTURE.md             # Current repository structure and behavior
└── README.md                   # Project entry point
```

The contents of `references/EdgeX/` and `references/XGesture/` are owned by their upstream repositories. The CuM repository records pinned commit references; it does not vendor or compile those projects.

## Current components

- `AGENTS.md` defines repository-wide coding-agent conventions, central design-document maintenance, submodule rules, Android engineering practices, and release/versioning rules.
- `docs/PROJECT_DESIGN.md` is the central source of truth for the intended CuM product, confirmed decisions, current direction, constraints, and open questions.
- `docs/RELEASE_WORKFLOW.md` and `docs/RELEASE_SIGNING.md` describe the planned Android CI build and distribution contract.
- `.gitmodules` registers EdgeX and XGesture as shallow, pinned Git submodules under `references/`.
- `scripts/bootstrap-references.sh` synchronizes and initializes those submodules for local and cloud-agent clones.
- `.github/workflows/android-build.yml.example` is a reusable Android CI workflow example. It is not yet an active app build workflow.

## Data and control flow

There is no Android runtime or application data flow in the repository yet.

At the repository/tooling level:

1. A developer or agent clones CuM with `--recurse-submodules`, or runs `bash scripts/bootstrap-references.sh` after a normal clone.
2. Git checks out the exact EdgeX and XGesture commits recorded by the CuM tree.
3. Agents read the central design document before making product-level decisions and update it when a feature's final form is confirmed.
4. The future Android implementation and CI workflow will be added after the Launcher and system-integration design is validated.

## Persistence and lifecycle

No application persistence or runtime lifecycle has been implemented yet.

The intended design requires Paged-Wallpaper configuration, image assets, and backup/restore data to remain logically separate from generic Launcher settings. The exact storage format and module boundaries remain open; see `docs/PROJECT_DESIGN.md`.

## Important current constraints

- QuickSwitch is not a supported or planned integration dependency.
- External reference repositories are read-only submodules, not Gradle dependencies.
- A normal Git clone does not initialize submodules unless recursive submodule cloning is enabled. Cloud/CI environments must explicitly initialize them.
- EdgeX is GPL-3.0 and XGesture is AGPL-3.0. Reusing code requires a separate license review; merely referencing their architecture does not authorize copying code.
- No Launcher base, Android application module, system hook implementation, IPC contract, or custom Recents implementation has been selected or implemented yet.

## Documentation boundaries

- Keep this file aligned with the code and repository contents that currently exist.
- Keep `docs/PROJECT_DESIGN.md` aligned with confirmed product behavior and current architectural decisions.
- Do not copy future design proposals into this file as if they were already implemented.
