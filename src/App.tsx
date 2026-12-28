import { useState } from "react";

type Status = "verified" | "needs-device" | "not-run" | "postponed";

const statusStyle: Record<Status, { label: string; cls: string }> = {
  verified: { label: "Verified here", cls: "bg-emerald-400/15 text-emerald-300 ring-emerald-400/30" },
  "needs-device": { label: "Needs a real phone", cls: "bg-amber-400/15 text-amber-300 ring-amber-400/30" },
  "not-run": { label: "Not executed", cls: "bg-sky-400/15 text-sky-300 ring-sky-400/30" },
  postponed: { label: "Postponed", cls: "bg-rose-400/15 text-rose-300 ring-rose-400/30" },
};

const gates: { text: string; status: Status; note: string }[] = [
  { text: "Native Kotlin + Jetpack Compose project compiles (Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21, SDK 35)", status: "verified", note: "compileDebugKotlin / assembleDebug succeeded" },
  { text: "Debug APK generated (app-debug.apk, com.gbz.os, minSdk 26)", status: "verified", note: "≈ 18 MB, manifest inspected with aapt2" },
  { text: "Manifest registers MAIN + HOME + DEFAULT and MAIN + LAUNCHER; no INTERNET, no QUERY_ALL_PACKAGES", status: "verified", note: "read back from the built APK" },
  { text: "44 JVM unit tests (parser, reminders, search, backup + encryption, themes, gestures, permissions)", status: "verified", note: "44 run · 0 failures" },
  { text: "Release (R8-minified) build", status: "verified", note: "see TESTING_REPORT.md for the exact result" },
  { text: "Android offers GBZ OS in the default-home chooser", status: "needs-device", note: "no emulator/phone available in the build sandbox" },
  { text: "Real installed apps, icons, launching, uninstall flow, voice, flashlight, brightness", status: "needs-device", note: "implemented against real APIs, not exercised on hardware" },
  { text: "Instrumented tests (Room, Compose UI)", status: "needs-device", note: "written and compiled, need an emulator to run" },
  { text: "GitHub Actions workflow on github.com", status: "not-run", note: "paths/tasks match the project; first run happens in your repo" },
  { text: "Third-party AppWidgetHost, notification listener, floating bubble", status: "postponed", note: "documented in RELEASE_NOTES.md — not faked" },
];

const features: [string, string][] = [
  ["Launcher core", "HOME/DEFAULT/LAUNCHER activity, onboarding with Android's role chooser, 1–3 home pages, dock, folders, long-press editor"],
  ["App drawer", "LauncherApps discovery, live install/remove/update refresh, grid/list, A–Z, search, favorites, recent, folders, hidden apps, icon LRU cache"],
  ["Design system", "Tokens, 9 themes + custom accent, glass panels, press feedback, focus rings, animated theme change, reduced-motion modes"],
  ["Personalization", "Appearance, home, icons, widgets, wallpaper (photo picker, blur, dim, aurora), animations, clock, gestures, search, reset"],
  ["GBZ AI", "Offline command engine with typo tolerance, aliases, confirmations, structured results, voice (on-device when available) and optional TTS"],
  ["Control center", "Real brightness, volume, flashlight; live Wi-Fi / Bluetooth / airplane / DND state that opens the correct Android panel"],
  ["Dashboard", "Device, battery, storage, memory and connectivity from standard Android APIs"],
  ["Productivity", "Notes, WorkManager reminders with permission handling, focus timer with history"],
  ["Privacy & backup", "Live permission center, JSON backup via SAF with validation, preview, merge and optional AES-256-GCM encryption"],
  ["Build & docs", "GitHub Actions debug + optional signed release, nine Markdown guides, COMMANDS.md"],
];

const tree = `android/
├─ .github/workflows/build.yml
├─ gradlew · gradle/wrapper/ · gradle/libs.versions.toml
├─ settings.gradle.kts · build.gradle.kts · gradle.properties
├─ README.md · BUILD_INSTRUCTIONS.md · INSTALLATION_GUIDE.md
├─ GITHUB_APK_GUIDE.md · PERMISSIONS_AND_PRIVACY.md · ARCHITECTURE.md
├─ TESTING_REPORT.md · RELEASE_NOTES.md · LICENSES.md · COMMANDS.md
└─ app/
   ├─ build.gradle.kts · proguard-rules.pro
   └─ src/
      ├─ main/AndroidManifest.xml · res/ (icons, themes, strings, values-ur)
      ├─ main/java/com/gbz/os/
      │  ├─ GbzApp.kt · AppContainer.kt
      │  ├─ core/ designsystem · navigation · database · datastore · platform
      │  ├─ launcher/ home · drawer · search · shortcuts · onboarding
      │  ├─ assistant/ commands · speech        ├─ controlcenter/ · dashboard/
      │  ├─ productivity/ notes · reminders · focus   ├─ privacy/ · backup/
      │  └─ personalization/ · developer/ · widgets/
      ├─ test/        5 unit-test suites (44 tests)
      └─ androidTest/ Room + Compose UI tests`;

function Logo({ size = 64 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 108 108" aria-label="GBZ OS logo" role="img">
      <defs>
        <linearGradient id="g1" x1="30" y1="26" x2="78" y2="82" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#22E3FF" />
          <stop offset="1" stopColor="#8B6CFF" />
        </linearGradient>
        <linearGradient id="g2" x1="44" y1="45" x2="64" y2="63" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#ffffff" />
          <stop offset="1" stopColor="#B59CFF" />
        </linearGradient>
      </defs>
      <path d="M54 26 L78 40 L78 68 L54 82 L30 68 L30 40 Z" fill="none" stroke="url(#g1)" strokeWidth="3.4" strokeLinejoin="round" />
      <path d="M44 45 L64 45 L44 63 L64 63" fill="none" stroke="url(#g2)" strokeWidth="4.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

function Pill({ s }: { s: Status }) {
  const st = statusStyle[s];
  return <span className={`shrink-0 rounded-full px-2.5 py-1 text-[11px] font-medium ring-1 ${st.cls}`}>{st.label}</span>;
}

export default function App() {
  const [tab, setTab] = useState<"features" | "github" | "tree">("features");

  return (
    <div className="min-h-screen bg-[#070A1A] text-slate-200" style={{ backgroundImage: "radial-gradient(1200px 600px at 10% -10%, rgba(124,108,255,.22), transparent), radial-gradient(900px 500px at 100% 0%, rgba(34,227,255,.14), transparent)" }}>
      <header className="mx-auto flex max-w-5xl flex-col items-center px-6 pb-10 pt-16 text-center">
        <Logo size={96} />
        <h1 className="mt-6 text-5xl font-extralight tracking-tight text-white sm:text-6xl">GBZ&nbsp;OS</h1>
        <p className="mt-2 bg-gradient-to-r from-cyan-300 to-violet-300 bg-clip-text text-lg font-medium text-transparent">Your phone. Reimagined.</p>
        <p className="mt-3 max-w-2xl text-sm text-slate-400">
          A native Android launcher and offline intelligent device companion (Kotlin · Jetpack Compose · Room · DataStore · WorkManager). Developed by <span className="text-slate-200">Ghassan Bin Zia</span>. Application ID <code className="rounded bg-white/10 px-1.5 py-0.5 text-xs">com.gbz.os</code>.
        </p>
        <p className="mt-4 max-w-2xl rounded-xl border border-amber-300/20 bg-amber-300/5 px-4 py-3 text-xs leading-relaxed text-amber-200/90">
          This web page is only the delivery hub. GBZ OS itself is the Android project in the ZIP below — it is not a web app and not a custom firmware. It layers on top of stock Android and needs no root.
        </p>
        <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
          <a href="./gbz-os-android-project.zip" download className="rounded-xl bg-gradient-to-r from-violet-500 to-blue-500 px-6 py-3 text-sm font-semibold text-white shadow-lg shadow-violet-900/40 transition hover:brightness-110 focus:outline-none focus-visible:ring-2 focus-visible:ring-cyan-300">
            Download project ZIP
          </a>
          <a href="./app-debug.apk" download className="rounded-xl border border-white/15 bg-white/5 px-6 py-3 text-sm font-semibold text-white transition hover:bg-white/10 focus:outline-none focus-visible:ring-2 focus-visible:ring-cyan-300">
            Download app-debug.apk
          </a>
        </div>
        <p className="mt-3 text-xs text-slate-500">The APK is a personal-testing debug build signed with a debug key. Install it only on devices you own.</p>
      </header>

      <main className="mx-auto max-w-5xl space-y-12 px-6 pb-24">
        <section aria-labelledby="gates">
          <h2 id="gates" className="mb-4 text-xl font-semibold text-white">Release gates — what was actually verified</h2>
          <ul className="space-y-2">
            {gates.map((g) => (
              <li key={g.text} className="flex items-start justify-between gap-4 rounded-2xl border border-white/10 bg-white/[0.04] p-4 backdrop-blur">
                <div>
                  <p className="text-sm text-slate-100">{g.text}</p>
                  <p className="mt-1 text-xs text-slate-500">{g.note}</p>
                </div>
                <Pill s={g.status} />
              </li>
            ))}
          </ul>
        </section>

        <section>
          <div role="tablist" aria-label="Project details" className="mb-5 inline-flex rounded-xl border border-white/10 bg-white/5 p-1">
            {([["features", "Implemented"], ["github", "Build on GitHub"], ["tree", "Project files"]] as const).map(([id, label]) => (
              <button key={id} role="tab" aria-selected={tab === id} onClick={() => setTab(id)} className={`rounded-lg px-4 py-2 text-sm transition focus:outline-none focus-visible:ring-2 focus-visible:ring-cyan-300 ${tab === id ? "bg-violet-500/30 text-white" : "text-slate-400 hover:text-white"}`}>
                {label}
              </button>
            ))}
          </div>

          {tab === "features" && (
            <div className="grid gap-3 sm:grid-cols-2">
              {features.map(([t, d]) => (
                <div key={t} className="rounded-2xl border border-white/10 bg-white/[0.04] p-4">
                  <h3 className="text-sm font-semibold text-cyan-200">{t}</h3>
                  <p className="mt-1 text-sm text-slate-400">{d}</p>
                </div>
              ))}
              <div className="rounded-2xl border border-rose-300/20 bg-rose-300/5 p-4 sm:col-span-2">
                <h3 className="text-sm font-semibold text-rose-200">Postponed — and why</h3>
                <p className="mt-1 text-sm text-slate-400">
                  Third-party widget hosting, notification listener, floating bubble, drag-and-drop, weather/calendar widgets and downloadable AI models were not shipped in v1.0. They need on-device validation, special permissions or internet access that the privacy-first design deliberately avoids. Nothing in the app pretends they exist.
                </p>
              </div>
            </div>
          )}

          {tab === "github" && (
            <ol className="space-y-3 text-sm text-slate-300">
              {[
                "Create a GitHub repository and upload the contents of the android/ folder from the ZIP so gradlew and .github/ sit at the repository root.",
                "Open Actions → “Build GBZ OS APK” → Run workflow (it also runs on every push to main).",
                "The job installs JDK 17 + Android SDK, validates the Gradle wrapper, runs the unit tests, builds the debug APK and uploads it.",
                "Open the finished run → Artifacts → app-debug-apk → download, unzip, install.",
                "Optional signed release: add secrets GBZ_KEYSTORE_BASE64, GBZ_KEYSTORE_PASSWORD, GBZ_KEY_ALIAS, GBZ_KEY_PASSWORD, then run the workflow with “Also build a SIGNED release APK”. A missing secret fails with a clear message. Never commit a keystore.",
                "On your phone: Settings → Apps → Default apps → Home app → GBZ OS (onboarding also opens this chooser).",
              ].map((t, i) => (
                <li key={i} className="flex gap-3 rounded-2xl border border-white/10 bg-white/[0.04] p-4">
                  <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-violet-500/30 text-xs font-semibold text-white">{i + 1}</span>
                  <span>{t}</span>
                </li>
              ))}
            </ol>
          )}

          {tab === "tree" && (
            <pre className="overflow-x-auto rounded-2xl border border-white/10 bg-black/40 p-5 text-xs leading-relaxed text-slate-300">{tree}</pre>
          )}
        </section>
      </main>

      <footer className="border-t border-white/10 py-8 text-center text-xs text-slate-500">
        GBZ OS · Developed by Ghassan Bin Zia · Offline-first · Privacy-first · No INTERNET permission
      </footer>
    </div>
  );
}
