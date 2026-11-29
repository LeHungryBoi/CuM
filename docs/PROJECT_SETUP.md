# Starting a project from this template

1. Create a new repository using GitHub's **Use this template** action.
2. Keep `AGENTS.md`, `ARCHITECTURE.md`, and the signing guidance.
3. Copy `.github/workflows/android-build.yml.example` to `.github/workflows/build.yml` once the Android Gradle project exists.
4. Configure the release signing environment variables in Gradle and add the four GitHub Actions secrets listed in `docs/RELEASE_SIGNING.md`.
5. Keep the copied rolling-release workflow: pushes to the repository's configured default branch update the stable `latest` Release; pushes to other branches update their own branch-specific Pre-releases. PRs validate without publishing.
6. Set the actual Gradle tasks, application ID, package layout, and APK output path in the workflow.
7. Replace the architecture starter text with the real module map and data flow.

The template intentionally stays small. Add dependencies and abstractions only when a project needs them.
