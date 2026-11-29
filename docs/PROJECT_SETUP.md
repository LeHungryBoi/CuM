# Starting a project from this template

1. Create a new repository using GitHub's **Use this template** action.
2. Keep `AGENTS.md`, `ARCHITECTURE.md`, and the signing guidance.
3. Keep `.github/workflows/android-build.yml` and `.github/workflows/cleanup-releases.yml` active.
4. Configure the four release signing GitHub Actions secrets listed in `docs/RELEASE_SIGNING.md` (until configured, CI falls back to `debug.keystore.base64`).
5. Every branch push builds and publishes a new uniquely tagged Release (`v<versionName>` on the default branch; Pre-release on other branches), and `cleanup-releases.yml` keeps the newest 3 releases. PRs validate without publishing.
6. Set the actual Gradle tasks, application ID, package layout, and APK output path in the workflow.
7. Replace the architecture starter text with the real module map and data flow.

The template intentionally stays small. Add dependencies and abstractions only when a project needs them.
