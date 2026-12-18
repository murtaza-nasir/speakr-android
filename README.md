<h1 align="center">Speakr for Android</h1>

<p align="center">
  Official native Android app for <a href="https://github.com/murtaza-nasir/speakr">Speakr</a>, designed for phones, foldables, and tablets.
</p>

<p align="center">
  <a href="LICENSE"><img alt="AGPL v3" src="https://img.shields.io/badge/License-AGPL_v3-blue.svg"></a>
  <a href="https://github.com/murtaza-nasir/speakr-android/releases/latest"><img alt="Latest Version" src="https://img.shields.io/badge/version-0.1.0-brightgreen.svg"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84.svg">
</p>

<p align="center">
  <a href="https://github.com/murtaza-nasir/speakr-android/releases/latest">Download APK</a> •
  <a href="docs/screenshots.md">Screenshots</a> •
  <a href="docs/setup-and-sso.md">Setup &amp; SSO</a> •
  <a href="SECURITY.md">Security</a> •
  <a href="CONTRIBUTING.md">Contributing</a>
</p>

---

Speakr for Android connects directly to your self-hosted Speakr server so you can record meetings, browse and search your library, read summaries and synced transcripts, and chat with Ambrose from your phone, foldable, or tablet.

## Screenshots

<p align="center">
  <img src="docs/assets/screenshots/fold-open-light-detail-expanded.png" alt="Speakr on unfolded foldable showing side-by-side transcript and AI summary" width="760" />
  <br />
  <em>Unfolded foldable with collapsed sidebar: waveform player and side-by-side synced Transcript and AI Summary</em>
</p>

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/assets/screenshots/phone-light-recordings.png" alt="Phone recordings library" width="200" /><br />
      <em>Recordings Library</em>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/screenshots/phone-dark-detail-transcript.png" alt="Synced transcript in dark mode" width="200" /><br />
      <em>Synced Transcript (Dark)</em>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/screenshots/phone-light-record.png" alt="Live audio capture with notes" width="200" /><br />
      <em>Live Capture &amp; Notes</em>
    </td>
    <td align="center" width="25%">
      <img src="docs/assets/screenshots/phone-light-inquire.png" alt="Ambrose AI chat with clickable citations" width="200" /><br />
      <em>Ambrose Citations</em>
    </td>
  </tr>
</table>

<p align="center">
  <img src="docs/assets/screenshots/fold-open-light-record-tabletop.png" alt="Foldable tabletop live recording posture" width="380" />
  <img src="docs/assets/screenshots/fold-open-dark-detail-expanded.png" alt="Unfolded foldable split view in dark mode" width="380" />
  <br />
  <em>Tabletop hands-free recording posture (left) and dark mode split view (right). See the full gallery in <a href="docs/screenshots.md">docs/screenshots.md</a>.</em>
</p>

## Requirements

- Android 10 or newer.
- A self-hosted Speakr server reachable over HTTPS (or HTTP on a private LAN or VPN).

## Installation

1. On your Android device, open the [latest GitHub Release](https://github.com/murtaza-nasir/speakr-android/releases/latest) and download the `speakr-android-*.apk` file.
2. Tap the downloaded APK to install it. If prompted by Android, allow installing apps from your browser or file manager.
3. Open Speakr and connect it to your server (see below).

## Connecting to your server

1. Enter your Speakr server address (for example, `https://speakr.example.com`). The app automatically detects which sign-in options your server has enabled.
2. Sign in with SSO/OIDC, your username and password, or a personal API token from your Speakr account settings.

For more details on SSO setup, API token permissions, Quick Settings recording, Share Target, and battery settings for long recordings, see [docs/setup-and-sso.md](docs/setup-and-sso.md).

## Features

### Adaptive phone, foldable, and tablet layouts

- **Compact phones and folded cover screens**: 4-tab bottom navigation (`Recordings`, `Record`, `Ambrose`, `Settings`), single-row filter chips, badged notifications bell, sticky waveform audio player, and full-screen recording detail.
- **Unfolded foldables and tablets**: Anchored navigation rail, collapsible two-pane sidebars in Recordings, Ambrose, and Settings, automatic side-by-side Transcript and Summary/Notes/Ambrose/Stats panels on wide screens, and dual-pane or tabletop live recording with a Markdown notes pad.

### Capture and offline queue

- Background microphone recording with wake lock, pause and resume, live waveform meter, silence warning, and live Markdown notes.
- Import audio or video files, share files into Speakr from other Android apps, start recording from a Quick Settings tile or app shortcut, and queue uploads offline with automatic retry once connectivity returns.

### Library, playback, and transcripts

- Keyword and semantic search, advanced filters, multi-select batch actions (archive, delete, move, tag, transcribe, merge), fast incremental sync, and offline reading and editing.
- Instant audio streaming with interactive waveform scrubbing, variable playback speed (`0.5x` to `2.5x`), and synced transcript Follow mode.
- Long-press and toolbar Edit mode, Find and Replace, transcript export (`.txt`, `.srt`, `.vtt`), translation, speaker identification with voice and AI suggestions, Markdown summary reading/editing/regeneration, and live processing progress banners that refresh automatically when finished.
- Personal notes with timestamp insertion, per-recording and library-wide Ambrose chat with clickable citations, calendar events, attachments, and public or internal sharing.

### Organization and settings

- Manage folders, tags, and speakers inside Settings (with quick shortcuts from Recordings filter menus), prompt templates, live processing queue controls, API tokens, webhooks and delivery replay, shares overview, and account usage.

## Privacy and security

- **Direct to your server**: All audio, transcripts, summaries, and chat messages go directly between your device and your Speakr server.
- **No analytics or trackers**: The app contains no advertising SDKs, crash reporting services, or third-party telemetry.
- **Encrypted local storage**: Sign-in tokens are encrypted on your device using Android Keystore.

See [SECURITY.md](SECURITY.md) for the security model and vulnerability reporting process.

## Development

If you want to build Speakr for Android from source, only Docker (`ghcr.io/cirruslabs/android-sdk:35`) or a local Android SDK 35 + JDK 17 setup is required:

```sh
./build.sh :app:assembleDebug
./build.sh :app:assembleRelease
./build.sh :app:testDebugUnitTest
```

Install a local debug build onto a connected device:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

See [docs/architecture.md](docs/architecture.md) for the codebase overview, on-device QA tests, release signing configuration, and maintainer tools, and [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## License

Licensed under the GNU Affero General Public License v3.0 ([LICENSE](LICENSE)), with commercial dual-licensing available under the same terms as Speakr (see [CLA.md](CLA.md)).
