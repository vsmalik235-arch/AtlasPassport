# Security & Privacy Policy

## Privacy by Design
- **No developer backend or servers:** AtlasPassport has zero accounts, zero analytics, zero telemetry, zero advertising SDKs, and zero crash-reporting endpoints. Nothing in the app sends data back to the repository author.
- **On-device storage:** All trips, POIs, travel guidelines, photos, and passport stamps live locally inside app-scoped storage (`filesDir` and Room database). Cloud backup is disabled (`android:allowBackup="false"`).
- **Foreground-only GPS:** `ACCESS_BACKGROUND_LOCATION` is not declared or requested. Location updates run only while the app is open in the foreground and stop immediately when you leave the app.
- **HTTPS-only & System CAs:** Cleartext HTTP is blocked via `network_security_config.xml` and `android:usesCleartextTraffic="false"`. Only system certificate authorities are trusted.
- **No coordinate logging:** OkHttp HTTP logging is disabled (`Level.NONE`) so request URLs containing coordinates are never written to Logcat.
- **Minimal component exposure:** `GeofenceBroadcastReceiver`, `FileProvider`, and startup providers are all `android:exported="false"`.

## Network & IP Notice
When using online features (OpenFreeMap tiles, Photon/Nominatim search, Overpass POIs, Wikivoyage/Wikipedia guides, or OSRM routing), requests go directly from **your device** to those public open-source APIs over HTTPS. As with any internet connection, those providers see the caller's IP address (never the app author's IP). To hide your IP while online, use a VPN or rely on downloaded offline packs in Airplane Mode.

## Reporting Issues
Please open a GitHub issue on this repository without including personal coordinates, photos, or private credentials.
