# AtlasPassport

An offline-first Android **World Travel Journal & Map** app built with Kotlin, Jetpack Compose, Material 3, Hilt, Room, WorkManager, Coil, and MapLibre Native.

All mapping, geocoding, POI discovery, travel guides, and routing use **free, open-source APIs** — zero API keys or billing accounts required.

---

## Features

- **Offline-First Architecture:** Room (`AtlasDatabase`) is the single source of truth across 5 tables (`travel_places`, `local_pois`, `timeline_entries`, `passport_stamps`, `cached_routes`). Includes a live Online/Offline status pill via `ConnectivityManager` and a WorkManager auto-sync queue (`NetworkType.CONNECTED`).
- **MapLibre Native + OpenFreeMap Vector Tiles:** Renders OpenFreeMap Liberty style with custom Android Vector Drawables for visited/unvisited destination seals and 6 color-coded POI categories (`Shop`, `Restaurant`, `Hotel`, `Lodge`, `Camp`, `Monument`) with toggleable filter chips.
- **Foreground-Only Live GPS:** Displays MapLibre's live pulsing location puck while using the app (`ON_START`/`ON_RESUME` only — stops immediately when backgrounded), auto-centers on first fix, and routes from your real location.
- **"Current Travel" Offline Pack Downloader:** Marking a destination as `CURRENT_TRAVEL` launches `DownloadAreaPackWorker` with a foreground progress notification (`dataSync`) to:
  1. Download a 12 km radius offline map tile pack via MapLibre `OfflineManager`
  2. Cache all 6 POI categories from the Overpass API
  3. Cache Wikivoyage/Wikipedia travel guidelines and extract local specialty keywords
- **Procedural Passport Stamp Generator:** Unlocks stamps via Geofencing (`GeofencingClient` + `GeofenceBroadcastReceiver`) or manual check-in. Shared Android `Canvas` renderer powers both live Compose previews and offscreen `640×640` PNG exports (`filesDir/passport_stamps/`), driven by detected or user-editable local specialties.
- **Chronological Timeline & Photos:** Attach photos via Android Photo Picker or Camera (`FileProvider`), compressed into `filesDir/travel_photos/` with EXIF date/GPS metadata extraction.

---

## Free APIs Used

| Purpose | API |
|---|---|
| Vector Map Tiles & Offline Packs | [OpenFreeMap](https://openfreemap.org/) (`https://tiles.openfreemap.org/styles/liberty`) |
| Geocoding / Search | [Photon](https://photon.komoot.io/api/) with [Nominatim](https://nominatim.openstreetmap.org/) fallback |
| Local POIs (6 categories) | [Overpass API](https://overpass-api.de/api/interpreter) |
| Travel Guides & Specialties | [Wikivoyage](https://en.wikivoyage.org/w/api.php) & [Wikipedia REST](https://en.wikipedia.org/api/rest_v1/page/summary/) |
| Routing | [OSRM Public API](https://router.project-osrm.org/) (cached polyline / straight-line offline fallback) |

Requests include a custom `User-Agent` header via `UserAgentInterceptor`.

---

## Tech Stack

- **UI:** Jetpack Compose, Material 3, Navigation Compose, Coil
- **DI & Async:** Hilt, `HiltWorkerFactory`, WorkManager, Kotlin Coroutines & Flow
- **Storage:** Room (schema exported in `app/schemas/`), `ExifInterface`, app-scoped internal storage
- **Networking:** Retrofit 2, OkHttp 4, `kotlinx.serialization`
- **Maps & Location:** MapLibre Native (`org.maplibre.gl:android-sdk:11.11.0`, OpenGL ES), Play Services Location
- **Tests:** JUnit 4, Robolectric (in-memory Room DAO verification), Coroutines Test, MockK, Turbine

---

## Build & Test

Requires JDK 17+ and Android SDK 35 (`minSdk = 26`, `targetSdk = 35`).

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Security & Privacy

- Zero developer servers, telemetry, analytics, or ad SDKs — nothing reports back to the repository author.
- Foreground-only GPS (`ACCESS_BACKGROUND_LOCATION` is not declared or requested).
- HTTPS-only with system CAs (`network_security_config.xml`), cloud backups disabled (`allowBackup="false"`), and HTTP URL logging disabled (`Level.NONE`).
- See [SECURITY.md](SECURITY.md) for details.

---

## License

Released into the public domain under [The Unlicense](LICENSE).

