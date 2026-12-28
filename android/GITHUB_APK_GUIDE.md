# Building the APK on GitHub (works from an Android phone browser)

## 1. Create the repository
1. In the GitHub app/website tap **+ → New repository**, name it e.g. `gbz-os`, keep it Private or Public, **Create**.
2. Upload this project's files so that `gradlew`, `settings.gradle.kts`, `app/` and the hidden folder `.github/` are at the **repository root** (not inside an extra folder).
   * Easiest from a computer: unzip the project, `git init`, `git add .`, `git commit`, `git push`.
   * From a phone: use *Add file → Upload files*. Hidden folders (`.github`) may be skipped by phone file pickers – if so, create `.github/workflows/build.yml` manually with *Add file → Create new file* and paste the workflow text. `gradle/wrapper/gradle-wrapper.jar` must be uploaded too.
3. The default branch must be named **main** for automatic builds on push.

## 2. Run the build
* **Actions** tab → *Build GBZ OS APK* → **Run workflow** (manual), or just push to `main`.
* The job: checks out → JDK 17 → Android SDK → Gradle cache → wrapper validation → **unit tests** → **assembleDebug** → uploads the APK.
* If tests or compilation fail the run is red and the log shows why; no APK is published for a failing build.

## 3. Download the APK
Open the finished run → scroll to **Artifacts** → **app-debug-apk** (and `unit-test-reports`). Download, unzip, install (INSTALLATION_GUIDE.md).

## 4. Optional: signed release APK
A release APK is only signed with *your* key if you provide one. Never commit a keystore.

1. Create a keystore once (on any computer with Java):
   ```bash
   keytool -genkeypair -v -keystore gbz-release.jks -alias gbz -keyalg RSA -keysize 4096 -validity 10000
   base64 -w0 gbz-release.jks > keystore.b64      # macOS: base64 -i gbz-release.jks -o keystore.b64
   ```
2. GitHub → repository **Settings → Secrets and variables → Actions → New repository secret**, add:

   | Secret | Value |
   |---|---|
   | `GBZ_KEYSTORE_BASE64` | contents of `keystore.b64` |
   | `GBZ_KEYSTORE_PASSWORD` | keystore password |
   | `GBZ_KEY_ALIAS` | `gbz` (the alias you chose) |
   | `GBZ_KEY_PASSWORD` | key password |
3. **Actions → Build GBZ OS APK → Run workflow → tick “Also build a SIGNED release APK”**.
4. The `release` job fails with a clear message naming any missing secret, verifies the signature with `apksigner`, then uploads **app-release-apk**. The debug job is independent and always runs first.
5. Back up `gbz-release.jks` and its passwords safely – losing them means future updates can't be installed over existing installs.

The workflow was written against documented action versions (`checkout@v4`, `setup-java@v4`, `android-actions/setup-android@v3`, `gradle/actions/setup-gradle@v4`, `upload-artifact@v4`). It has **not** been executed on GitHub by the author of this package; see TESTING_REPORT.md.
