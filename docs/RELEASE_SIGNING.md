# Release signing

Android updates must be signed with the same certificate as the installed version. Changing the key breaks in-place updates, including updates delivered through Obtainium.

## Required GitHub Actions secrets

Create a release keystore locally and add these repository secrets:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded keystore bytes.
- `ANDROID_KEYSTORE_PASSWORD`: Keystore password.
- `ANDROID_KEY_ALIAS`: Key alias.
- `ANDROID_KEY_PASSWORD`: Key password.

Keep the original keystore and its passwords in a secure backup outside the repository. Do not commit the keystore, a base64 copy, or passwords.

Example local generation command (choose a unique alias and strong passwords):

```bash
keytool -genkeypair -v -keystore release-key.jks -alias release -keyalg RSA -keysize 4096 -validity 10000
base64 -w 0 release-key.jks
```

Copy the base64 output directly into the `ANDROID_KEYSTORE_BASE64` secret. Do not paste it into issues, chat, source files, or build logs.

When all four signing secrets are configured, `android-build.yml` decodes and signs the release APK with your release key. If those secrets are not configured, it automatically falls back to `debug.keystore.base64` (or generates a signing keystore with `keytool` if needed) so commit builds never fail due to missing keys. Pull requests build a debug APK for validation only and do not publish Releases. Every pushed branch commit creates a new GitHub Release (`v<versionName>` on the default branch, or a branch-scoped Pre-release on other branches), while `cleanup-releases.yml` retains only the newest 3 releases. See `docs/RELEASE_WORKFLOW.md` for the complete build and cleanup lifecycle.

## Gradle signing configuration

Wire the release build type to the environment variables supplied by the example workflow. For a Kotlin DSL `app/build.gradle.kts`, the relevant pattern is:

```kotlin
android {
    signingConfigs {
        create("release") {
            storeFile = file(requireNotNull(System.getenv("ANDROID_KEYSTORE_PATH")))
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
```

Do not put these values in `gradle.properties`, source code, or committed workflow files.
