# Contributing to Speakr for Android

Thank you for your interest in contributing to Speakr for Android.

## Ways to contribute

- **Report bugs**: Open an issue describing your Android version, device model (including whether folded or unfolded on a foldable), Speakr server version, and steps to reproduce.
- **Suggest features**: Open a discussion or issue describing the workflow you need and how it maps to Speakr.
- **Improve documentation**: Clarifications to setup, SSO configuration, and build guides are always welcome.
- **Submit code**: Fix bugs, improve Compose performance, or add test coverage.

## Contributor License Agreement

Like [Speakr](https://github.com/murtaza-nasir/speakr), Speakr for Android is dual-licensed under AGPLv3 and a commercial license. By submitting a pull request to this repository, you agree to the terms of the [Contributor License Agreement](CLA.md). You retain copyright ownership of your contribution.

## Development workflow

1. Fork the repository and create a branch from `master`.
2. Keep changes focused and maintain full parity with the Speakr API v1 contract rather than duplicating server logic on the client.
3. Follow standard Kotlin and Jetpack Compose conventions:
   - Keep high-frequency state streams (such as playback position ticks) isolated to leaf composables so root screens do not recompose unnecessarily.
   - Run JSON decoding, disk I/O, and network calls off the main thread (`Dispatchers.IO` / `Dispatchers.Default`).
   - Add an explicit Room `Migration` and export the schema JSON whenever incrementing `SpeakrDatabase` version.
   - Keep visual tokens in `SpeakrTokens.kt` aligned with Speakr web CSS (`python3 tools/check_tokens.py --web-root /path/to/speakr`).
   - Follow the [design and styling guide](docs/styling-guide.md) (`SpeakrTopBar`, `SpeakrActionPill`, `SpeakrSelectorRow`, `SpeakrSheetHeader`, and `speakrLook.fieldShape` / `cardShape`) for all new UI work.
4. Verify your changes before opening a pull request:
   ```sh
   ./build.sh :app:testDebugUnitTest
   ./build.sh :app:compileDebugAndroidTestKotlin
   ./build.sh :app:assembleRelease
   ```
   If you have an Android device connected, also run `./tools/run_device_qa.sh --offline`.
5. Never commit personal server URLs, API tokens, keystores, or `keystore.properties`.
6. Write clear commit messages describing what changed and why, then open a pull request against `master`.
