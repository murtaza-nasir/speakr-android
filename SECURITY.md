# Security policy

## Supported versions

Security fixes are applied to the latest release on `master`.

## Reporting a vulnerability

If you discover a security issue in Speakr for Android, please do not open a public issue with exploit details.

Instead, report it privately via GitHub Security Advisories on this repository (or the parent [Speakr repository](https://github.com/murtaza-nasir/speakr/security/advisories/new)) with:

- A description of the issue and its potential impact.
- Steps to reproduce or a proof of concept.
- The app version, Android version, and Speakr server version affected.

I will acknowledge the report and coordinate a fix before public disclosure.

## Client security model

- **Credential storage**: API tokens and session state are stored locally with Android Keystore backed encryption (`EncryptedSharedPreferences` / Tink).
- **SSO authentication**: OIDC sign-in uses Chrome Custom Tabs with Proof Key for Code Exchange (PKCE, S256) and never embeds WebViews for identity provider login.
- **Scoped tokens**: Personal API tokens are scoped on the Speakr server (`read`, `write`, `upload`, `process`, `delete`, `share`, `account`) and can be revoked individually from Speakr Settings at any time.
- **Network transport**: HTTPS is recommended for all deployments. Local HTTP connections are only intended for private LAN or encrypted VPN (such as Tailscale or WireGuard) setups.
- **Zero third-party telemetry**: The app sends no data to any server other than the Speakr URL you configure.
