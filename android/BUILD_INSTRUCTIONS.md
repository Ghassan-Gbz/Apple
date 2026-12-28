# Build instructions

## Toolchain (pinned in `gradle/libs.versions.toml`)

| Component | Version |
|---|---|
| Gradle | 8.9 (wrapper) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin / Compose compiler plugin | 2.0.21 |
| KSP | 2.0.21-1.0.28 |
| Compose BOM | 2024.12.01 (Material 3) |
| Room / DataStore / WorkManager / Navigation | 2.6.1 / 1.1.1 / 2.10.0 / 2.8.5 |
| JDK | 17 |
| compileSdk / targetSdk / minSdk | 35 / 35 / 26 |

## Build locally

```bash
# 1. install JDK 17 and the Android SDK, then point to it
echo "sdk.dir=/path/to/Android/sdk" > local.properties
# 2. test + build
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`.

The repository's `gradle.properties` limits the Gradle heap (1.25 GB) and runs the Kotlin compiler in-process so the build also works on small machines. On a larger machine you may raise `org.gradle.jvmargs`.

## Optional: signed release

Provide these environment variables (or `-P` Gradle properties); nothing is stored in the repo:

```
GBZ_KEYSTORE_PATH  GBZ_KEYSTORE_PASSWORD  GBZ_KEY_ALIAS  GBZ_KEY_PASSWORD
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
```
Without them `assembleRelease` produces an **unsigned** APK (`app-release-unsigned.apk`) that cannot be installed.

## Instrumented tests (need an emulator or device)

```bash
./gradlew connectedDebugAndroidTest
```
