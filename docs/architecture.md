# Architecture and developer guide

Speakr for Android is a single-module Kotlin and Jetpack Compose application targeting Android 10 (API 29) through Android 15 (API 35).

## Package overview

```text
app/src/main/java/io/github/murtazanasir/speakr/
├── SpeakrApp.kt                  # Application class and AppGraph dependency container
├── data/
│   ├── api/                      # SpeakrApi (OkHttp + kotlinx.serialization) and DTOs
│   ├── auth/                     # SessionStore (EncryptedSharedPreferences), AuthManager, NativeSsoFlow
│   ├── db/                       # Room SpeakrDatabase, Entities, Daos, and schema migrations
│   ├── prefs/                    # AppPrefs (theme, color scheme, default folder)
│   ├── recorder/                 # Foreground RecordingService and audio capture pipeline
│   ├── repo/                     # SpeakrRepository, AudioPlayerController, ProcessingJobTracker
│   ├── share/                    # ShareReceiverActivity and QuickRecordTileService
│   └── sync/                     # WorkManager SyncWorker and UploadWorker
└── ui/
    ├── capture/                  # RecordScreen (compact, dual-pane, and tabletop postures)
    ├── inquire/                  # Ambrose chat, filter sheet, session switcher, clickable citations
    ├── look/                     # SpeakrTokens, SpeakrTheme, and shared UI primitives
    ├── onboarding/               # Server-first sign-in flow (SSO, password, token)
    ├── organize/                 # Folder, tag, and speaker organizer sheets
    ├── recordings/               # RecordingsListPane, RecordingDetailPane, DetailTabs, SpeakerIdSheet
    ├── settings/                 # SettingsScreen and management sub-screens
    └── shell/                    # AppRoot, AdaptiveShell, and WindowSizeClass posture logic
```

## Adaptive layout system

`ui/shell/AdaptiveShell.kt` and `ui/shell/FoldablePosture.kt` derive layout flags from `WindowSizeClass` and Jetpack WindowManager `FoldingFeature`:

- **Compact (< 600 dp)**: Bottom navigation bar, single-pane list or detail view, compact player and recorder.
- **Medium / Expanded (>= 600 dp, unfolded foldables and tablets)**: Anchored `NavigationRail` with Record FAB, collapsible two-pane list/detail layout, and automatic split Transcript + Summary/Notes/Ambrose/Stats panels whenever the detail pane reaches `>= 660 dp`.
- **Tabletop posture**: Half-opened horizontal hinge splits live recording controls on the bottom half and live waveform + notes on the top half.

## Data flow, caching, and performance

- **Offline-first Room cache**: `SpeakrDatabase` caches recordings, details, folders, tags, speakers, pending mutations (`pending_ops`), and queued uploads (`local_uploads`) with explicit SQLite indexes on hot filter/sort columns. Sync operations replace tables inside `@Transaction` blocks to avoid empty-list UI flashes, and JSON decoding runs on `Dispatchers.Default`.
- **Delta sync and ETag HTTP caching**: `SpeakrRepository` uses cursor-based delta sync (`/api/v1/recordings/changes`) when available, bounded concurrent page fetches on full sync, and a 20 MB OkHttp disk cache so Speakr's weak ETags return `304 Not Modified`.
- **Audio streaming and isolated recomposition**: `AudioPlayerController` streams directly via HTTP Range requests with `prepareAsync()` (falling back to local cached playback if needed and pruning the audio cache at 150 MB). The 200 ms playback position ticker emits on a separate `positionMs: StateFlow<Long>` collected only by leaf player and transcript composables, keeping root screens (`AppRoot`, `AdaptiveShell`, `RecordingDetailPane`) at zero recompositions per second during playback.
- **Live job tracking**: `ProcessingJobTracker` runs in `appScope` (surviving screen and tab recompositions), polls active server jobs while work is in flight, and refreshes the open recording detail and library in place upon completion.

## Building and verification

All Gradle tasks can run inside the containerized SDK via `./build.sh`:

```sh
./build.sh :app:testDebugUnitTest
./build.sh :app:compileDebugAndroidTestKotlin
./build.sh :app:lintVitalRelease
./build.sh :app:assembleRelease
```

On-device Compose tests (offline mocked UI suite and optional live-server smoke suite):

```sh
./tools/run_device_qa.sh --offline
./tools/run_device_qa.sh --live
```

Design token parity check against the Speakr web CSS:

```sh
python3 tools/check_tokens.py --web-root /path/to/speakr
```

Regenerating documentation screenshots in `docs/assets/screenshots/` (deterministic Roborazzi + Robolectric Native Graphics render, no physical device required):

```sh
./tools/capture_screenshots.sh
```

## Release signing and GitHub Releases

For local signed release builds, create a gitignored `keystore.properties` file in the repository root (or pass `SPEAKR_KEYSTORE_DIR=/path/to/dir`) with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`, then run `./build.sh :app:assembleRelease`.

Tagged releases (`v*`, for example `v0.1.0`) are built and published automatically by `.github/workflows/release.yml`, which attaches `speakr-android-<tag>.apk` and `SHA256SUMS.txt` to the GitHub Release. Configure these repository secrets so GitHub Actions signs release APKs:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded release `.jks` keystore file.
- `ANDROID_KEYSTORE_PASSWORD`: Keystore password.
- `ANDROID_KEY_ALIAS`: Signing key alias.
- `ANDROID_KEY_PASSWORD`: Signing key password.
