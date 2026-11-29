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

The example workflow deliberately fails its release job when signing secrets are absent. Pull requests can still build a debug APK for validation, but debug APKs are not uploaded as Actions Artifacts and are not used as user-facing downloads. Every pushed branch commit publishes a signed APK to that branch's rolling GitHub Release: the configured default branch updates the stable `latest` Release, while each other branch updates its own **Pre-release** slot. See `docs/RELEASE_WORKFLOW.md` for the complete branch and release lifecycle.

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
