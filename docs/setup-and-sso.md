# Setup, authentication, and device tips

This guide covers connecting Speakr for Android to your self-hosted Speakr server and configuring Android for reliable background capture.

## 1. Server URL and network reachability

When you launch Speakr for Android for the first time, enter the base URL of your Speakr instance (for example, `https://speakr.example.com`).

- If you omit the scheme, the app defaults to `https://`.
- For private home networks or VPNs (Tailscale, WireGuard, local LAN), `http://` addresses are also accepted.
- The app calls `GET /api/v1/auth/native-config` to discover which sign-in methods your server allows (SSO/OIDC, password login, and registration status).

## 2. Authentication methods

### SSO / OIDC (recommended when SSO is enabled)

Speakr for Android supports two OIDC modes automatically based on your server configuration:

1. **Server-mediated PKCE SSO (default)**: Works immediately whenever SSO is enabled on Speakr, with no extra identity provider setup. The app opens your Speakr SSO login in Chrome Custom Tabs with PKCE, exchanges the one-time authorization code for a scoped API token, and signs you in.
2. **Direct native OIDC (optional)**: If you prefer authenticating directly against your OIDC provider without routing through the Speakr web callback, set `SSO_NATIVE_CLIENT_ID` on your Speakr server and register the redirect URI `speakr://auth/callback` as a public PKCE client in your identity provider. The app detects this from `/api/v1/auth/native-config` and switches automatically.

### Username and password

When password sign-in is enabled on your Speakr server, enter your username (or email) and password. The server issues a scoped personal API token for the device, so your password is not stored on the phone.

On a server with LDAP sign-in, enter the login and password of your directory account.

### Personal API token

You can also sign in directly with an API token generated in Speakr under **Account > API Tokens**. Grant the scopes matching the features you plan to use:

| Scope | Used for |
|---|---|
| `read` | Listing recordings, viewing transcripts, summaries, folders, tags, speakers, and search |
| `write` | Renaming recordings, editing summaries/notes/transcripts, organizing folders/tags/speakers |
| `upload` | Recording and uploading audio/video files and attachments |
| `process` | Re-transcribing, regenerating summaries/titles, translating, speaker identification, Ambrose chat |
| `delete` | Deleting recordings, audio-only cleanup, deleting attachments or events |
| `share` | Creating and managing public and internal shares |
| `account` | Viewing usage budgets, webhooks, API tokens, and account settings |

### Signing in again

The sign-in page opens again when the server no longer accepts the token of the app, for example after the token was revoked or after the account was linked to an LDAP directory. Recordings and edits that are waiting for upload are kept and are sent after you sign in with the same account.

## 3. Background recording and battery optimization

Speakr runs a foreground service (`RecordingService`) with a partial wake lock so recordings continue when the screen turns off or you switch apps.

On devices with aggressive background power management, disable battery optimization for Speakr:

1. Open Android **Settings > Apps > Speakr > App battery usage**.
2. Select **Unrestricted** (or disable battery optimization for Speakr).

This ensures long meetings and queued WorkManager uploads finish reliably without being interrupted by the OS.

## 4. Quick capture shortcuts

- **Quick Settings tile**: Swipe down the Android Quick Settings shade, tap the edit pencil, and add the **Speakr Record** tile. A recording is started with one tap and stopped with the next tap. The recording is kept in the Record tab for review.
- **Launcher shortcut**: Long-press the Speakr app icon and tap **Record** to start a recording.
- **Record widget**: Add the **Record** widget to the home screen. A recording is started with one tap, and the running time is shown on the widget. With the next tap, the recording is stopped and the upload is queued.
- **Recording preset widget**: Add the **Recording preset** widget and set its name, folder, tags and language. Several of these widgets can be placed, for example one for lectures and one for meetings. With **Upload when stopped** turned off, the recording is kept in the Record tab for review.

A recording with a title or notes in the Record tab is not uploaded until it has been reviewed.
- **Android Share Target**: Share any audio or video file from another app (voice memo, messenger, file manager) directly to Speakr to queue it for upload.

## 5. Offline support

- **Reading**: Previously synced recording metadata, transcripts, summaries, notes, folders, tags, and speakers are cached locally in Room SQLite and remain readable offline.
- **Capture and edits**: New recordings, imported files, and metadata edits made offline are queued in the local outbox and synced automatically with idempotency keys once connectivity returns.
