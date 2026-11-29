# CuM — Control ur MultiVerse

CuM is an Android launcher and system-interaction project exploring a controllable multi-page workspace, integrated wallpaper rendering, gesture-driven navigation, app transitions, and a custom Recent Tasks experience.

The project is currently in its design and feasibility stage. The repository contains the central product design, coding-agent instructions, release guidance, and pinned upstream source references. It does not yet contain the Android application or Launcher implementation.

## Start here

- **[Project design](docs/PROJECT_DESIGN.md):** product direction, confirmed decisions, architecture proposals, reference repositories, open questions, and milestones.
- **[Architecture](ARCHITECTURE.md):** what is currently implemented in this repository.
- **[Agent instructions](AGENTS.md):** engineering conventions and the mandatory rule for keeping the central design current.

## Clone with references

The EdgeX and XGesture source repositories are pinned as read-only Git submodules under `references/`.

Clone them together with CuM:

```bash
git clone --recurse-submodules https://github.com/LeHungryBoi/CuM.git
```

For an existing clone, initialize or repair the submodules with:

```bash
bash scripts/bootstrap-references.sh
```

A normal `git clone` does not initialize submodules by default. Agent/cloud environments must run the bootstrap script or enable recursive submodules in their checkout action.

## Project principles

- Keep the Launcher, system bridge, and Paged-Wallpaper feature separated by responsibility.
- Keep Paged-Wallpaper settings, assets, and backup data independent from generic Launcher settings.
- Use root/LSPosed references for feasibility research; do not assume a root hook automatically replaces Android's real Recents or App Window transition system.
- Treat upstream repositories as pinned research references, not build dependencies.
- Do not depend on QuickSwitch.

## Build and release documentation

The repository retains the Android build and rolling-release template guidance for the implementation stage:

- [Release workflow and automatic versioning](docs/RELEASE_WORKFLOW.md)
- [Release signing](docs/RELEASE_SIGNING.md)

An Android Gradle project and its CI workflow must be added and configured before APK build/release instructions apply.
