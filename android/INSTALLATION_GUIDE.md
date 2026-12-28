# Installation guide (Android phone)

1. **Get the APK** – download `app-debug.apk` from the GitHub Actions artifact (see GITHUB_APK_GUIDE.md). Artifacts arrive as a ZIP; unzip it with your file manager.
2. **Allow installs** – when you tap the APK Android asks to allow *Install unknown apps* for your browser or file manager. Enable it for that one app.
3. **Install** – tap *Install*. Google Play Protect may warn that the app is unrecognised (it is a personal debug build signed with a debug key). Choose *Install anyway* only if you built it yourself.
4. **Open GBZ OS** and follow the four onboarding steps.
5. **Make it your home screen**
   * Onboarding step 3 → *Choose default home app* → pick **GBZ OS** → *Always*/*Set as default*.
   * Or later: **Settings → Apps → Default apps → Home app → GBZ OS** (menu names vary by manufacturer).
   * To go back to your old launcher choose it in the same screen. GBZ OS never prevents this.
6. **Optional permissions** (all can be skipped)
   * Notifications – reminders and focus alerts (Privacy center → *Allow*).
   * Microphone – only when you tap the mic in GBZ AI.
   * Modify system settings – only for the brightness slider (Control center → *Grant*).

## Updating
Install a newer APK over the old one – it keeps your data **if it is signed with the same key**. Debug builds from GitHub Actions use a per-runner debug key, so installing a later CI build over an earlier one may be refused; use GBZ OS → Backup first, uninstall, install the new APK, then restore. For seamless updates configure release signing (GITHUB_APK_GUIDE.md).

## Uninstalling
Set another launcher as default, then uninstall GBZ OS like any app.
