<p align="center"><img src="assets/brand/icon.png" width="96" alt="DeskWell icon"></p>

<h1 align="center">DeskWell for Android</h1>
<p align="center"><b>Your Personal Desk Wellness Assistant</b><br>
Free, open-source reminders to drink water, stand up, move, rest your eyes and stretch, with friendly offline voice reminders in Bangla and English.<br>
Kotlin · Jetpack Compose · Material 3</p>

<p align="center">Original concept & voice packs by <a href="https://www.linkedin.com/in/mdashikali/"><b>Md Ashik Ali</b></a> · MIT licensed · no account, no ads, no tracking</p>

---

## Features

- **Reminders** for water, standing, walking, eye rest (20-20-20), stretching, posture, breathing, short rests, meals and custom categories.
- **Flexible scheduling**: every N minutes, fixed times, specific dates or once; weekdays; work hours with breaks (including night shifts across midnight); quiet hours; start/end dates; DST-aware wall-clock scheduling.
- **Interactive popup + voice + notification**: Done, Snooze (custom preset durations), Skip, and Not today actions, with no missed-reminder burst after sleep.
- **Voice Studio & Gemini TTS**: bundled ElevenLabs voice packs **Akib (male)** and **Rimjhim (female)** in Bangla and English, Gemini AI script & natural voice audio synthesis saved offline, Android system Text-to-Speech fallback, and custom audio clip upload via Android's document picker.
- **AI Wellness Coach (Firebase AI Logic + Gemini)**: smart routine & water-goal insights (suggest-and-confirm only), bilingual Bangla & English wellness chat assistant with read-aloud, and multimodal desk posture & eye-care photo analysis.
- **Wellness tools**: Water tracker with daily goal, quick presets, undo, and 7-day bar chart; guided Movement & 20-20-20 Eye Care timers; Focus / Meeting mode; Pause controls; History log with CSV export.
- **Backup & restore**: canonical JSON export/import sealed with a SHA-256 checksum (compatible with DeskWell v1 backups), optional automatic daily local backups, and safety backups prior to restore.
- **Appearance**: Material 3 light, dark, and system theme modes, 12/24-hour clock format, and English, Bangla, and German reminder messages.

**Privacy.** Your schedules, logs, and AI history stay on your device in a local Room database and app-private storage. Only explicit AI Coach, Chat, TTS, or photo check requests send context to Gemini via Firebase AI Logic with App Check protection.

**Health note.** DeskWell is a general wellness and habit tool. It does not diagnose, treat, or prevent any medical condition.

## Android Project Layout

```
app/src/main/java/com/example/
  domain/      Pure Kotlin models, defaults, DST-safe scheduler, progress, voice/audio helpers, SHA-256 backup
  data/        Room database, DAOs, repository, automatic daily backups, CSV export
  engine/      AlarmManager + WorkManager scheduling engine, MediaPlayer/TTS VoicePlayer, notifications
  ui/          Jetpack Compose Material 3 theme, adaptive navigation, ViewModel, and all screens
app/src/main/assets/voices/
  akib/        Bundled ElevenLabs clips (Bangla & English)
  rimjhim/     Bundled ElevenLabs clips (Bangla & English)
app/src/test/
  SchedulerFixtureTest.kt   Unit tests covering scheduling fixtures, DST, night shifts, audio sniffing, and backups
```

## Build & Test

### Build APK automatically on GitHub

1. Push this repository to GitHub (the workflows in `.github/workflows/` are included automatically).
2. Open the **Actions** tab → **Build Android APK** (triggers automatically on every push to `main`/`master` or manually via **Run workflow**).
3. Download **`DeskWell-debug-apk`** from the workflow run artifacts to get an installable `app-debug.apk`.
4. To publish a GitHub Release with attached APKs, push a version tag (e.g. `git tag v0.1.0 && git push origin v0.1.0`) or run the **Release Android APK** workflow manually.

**Optional Firebase AI config on GitHub:** If `app/google-services.json` is not committed in your GitHub repository, the workflow still builds the APK with a placeholder, and you can add `GOOGLE_SERVICES_JSON` (or `GOOGLE_SERVICES_JSON_BASE64`) under **Settings → Secrets and variables → Actions** to enable live Gemini AI features in GitHub-built APKs.

**Optional signed Release APK on GitHub:** Add these repository secrets under **Settings → Secrets and variables → Actions** to automatically sign the release APK (`DeskWell-release-signed.apk`):
- `SIGNING_KEYSTORE_BASE64` (base64-encoded `.jks`/`.keystore` file)
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

### Build locally

- Debug APK (Linux/macOS): `./gradlew :app:assembleDebug`
- Debug APK (Windows): `gradlew.bat :app:assembleDebug`
- Release APK: `./gradlew :app:assembleRelease`
- Run unit tests: `./gradlew :app:testDebugUnitTest`

## Limitations & Omissions vs Desktop/Extension

- **Desktop tray, floating windows & autostart**: replaced by Android system notifications, `AlarmManager`, `WorkManager` heartbeat, and `BOOT_COMPLETED` receiver.
- **Browser/desktop idle detection**: omitted on Android (requires desktop OS or browser extension APIs).
- **Cloud sync**: user account cloud sync is omitted; use SHA-256 JSON export/import to move backups between devices. AI features use Firebase AI Logic without requiring login or manual API keys.

## Credits

- Original DeskWell app & Akib voice by **Md Ashik Ali** · [LinkedIn](https://www.linkedin.com/in/mdashikali/)
- Bundled voices generated with [ElevenLabs](https://elevenlabs.io).

## License

[MIT](LICENSE) © 2026 Md Ashik Ali
