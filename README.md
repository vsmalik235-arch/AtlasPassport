# AtlasPassport V2

An offline-first Android **World Map, Navigator & Travel Journal** app (`v2.0.0`) built with Kotlin, Jetpack Compose, Material 3, Hilt, Room, WorkManager, Coil, and MapLibre Native.

All mapping, geocoding, POI discovery, travel guides, and routing use **free, open-source APIs** — zero API keys or billing accounts required.

---

## Features in V2 (`v2.0.0`)

- **Google Maps–Style Everyday Map & Search:**
  - Floating search pill directly on the Map merging **instant offline results** (saved trips + cached POIs) with **proximity-biased live Photon/Nominatim autocomplete** and distance from your live location.
  - **`Search area`** chip querying Overpass for nearby places wherever you're looking — even without saving a trip first.
  - **Long-press anywhere** in the world to drop a custom pin (Directions, Nearby POIs, Save to Trips, or Save + 12 km Offline Pack).
  - **Live Map Style Switcher:** Toggle between OpenFreeMap **Liberty**, **Bright**, and **Dark** styles.
- **Multi-Mode Directions & Turn-by-Turn Steps:**
  - **Drive / Walk / Cycle** routing via OSRM (`steps=true`) with live distance, ETA, expandable turn-by-turn steps, and **Follow / Compass** mode (with cached polyline / straight-line offline fallback).
- **World Map & Great-Circle Flight Arcs:**
  - Global OpenStreetMap vector tiles covering India, Singapore, China, Japan, Europe, and everywhere else.
  - **Globe / World View** button zooming smoothly out to fit all destinations connected by curved dashed gold great-circle arcs.
- **Foreground-Only Live GPS:**
  - Displays MapLibre's pulsing location puck strictly while using the app (`ON_START`/`ON_RESUME` only — stops immediately when backgrounded). `ACCESS_BACKGROUND_LOCATION` is not declared or requested.
- **Offline-First & "Current Travel" Pack Downloader:**
  - Room (`AtlasDatabase`) is the single source of truth across 5 tables (`travel_places`, `local_pois`, `timeline_entries`, `passport_stamps`, `cached_routes`).
  - Marking a destination as `CURRENT_TRAVEL` launches `DownloadAreaPackWorker` with a foreground progress notification (`dataSync`) to cache a 12 km offline map tile pack, all 6 POI categories (`Shop`, `Restaurant`, `Hotel`, `Lodge`, `Camp`, `Monument`), and Wikivoyage/Wikipedia travel guidelines + specialty keywords.
- **Procedural Passport Stamp Generator:**
  - Unlocks stamps via check-in or geofence handler using a shared Android `Canvas` renderer (`PassportStampCanvas` + `640×640` PNG export in `filesDir/passport_stamps/`) driven by detected or user-editable local specialties.
- **Chronological Timeline & Safe Photo Storage:**
  - Attach photos via Android Photo Picker or Camera (`FileProvider`), compressed into `filesDir/travel_photos/` with EXIF date/GPS extraction and magic-byte header validation.
- **Atlas Shield (Local Security & Media Guard):**
  - On-demand local self-audit checking APK signing certificate SHA-256, runtime environment indicators, foreground-only location policy, disabled cloud backup / HTTPS-only enforcement, and magic-byte/size/path-traversal scanning across stored media.
- **Redesigned Adaptive App Icon:**
  - Midnight-to-teal gradient globe backdrop, sunset coral-terracotta map pin, brushed champagne-gold compass star, sweeping orbital arc, and Material You monochrome icon layer.

> **Travel tip for mainland China:** Standard GPS and OpenStreetMap/OpenFreeMap tiles both use WGS-84 coordinates (pins stay accurate), but online APIs can be slow or blocked inside China — download each destination's 12 km offline pack before flying.

---

## Free APIs Used

| Purpose | API |
|---|---|
| Vector Map Tiles & Offline Packs | [OpenFreeMap](https://openfreemap.org/) (`liberty` / `bright` / `dark`) |
| Geocoding / Search | [Photon](https://photon.komoot.io/api/) (proximity-biased) with [Nominatim](https://nominatim.openstreetmap.org/) fallback |
| Local POIs (6 categories) | [Overpass API](https://overpass-api.de/api/interpreter) |
| Travel Guides & Specialties | [Wikivoyage](https://en.wikivoyage.org/w/api.php) & [Wikipedia REST](https://en.wikipedia.org/api/rest_v1/page/summary/) |
| Routing & Turn Steps | [OSRM Public API](https://router.project-osrm.org/) (cached polyline / straight-line offline fallback) |

Requests use an anonymous `User-Agent` header (`AtlasPassport/2.0 (Offline Travel Journal; Android)`).

---

## Tech Stack

- **UI:** Jetpack Compose, Material 3, Navigation Compose, Coil
- **DI & Async:** Hilt, `HiltWorkerFactory`, WorkManager, Kotlin Coroutines & Flow
- **Storage:** Room (schema exported in `app/schemas/`), `ExifInterface`, app-scoped internal storage
- **Networking:** Retrofit 2, OkHttp 4 (`Level.NONE` logging), `kotlinx.serialization`
- **Maps & Location:** MapLibre Native (`org.maplibre.gl:android-sdk:11.11.0`, OpenGL ES), Play Services Location
- **Tests:** JUnit 4, Robolectric (in-memory Room DAO tests), Coroutines Test, MockK, Turbine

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
- HTTPS-only with system CAs (`network_security_config.xml`), cloud backups disabled (`allowBackup="false"`), R8 release minification enabled, and HTTP URL logging disabled (`Level.NONE`).
- Magic-byte, file-size, extension, and canonical-path validation for imported photos (`AtlasSecurityGuard`).
- See [SECURITY.md](SECURITY.md) for details (including Android's sandbox boundary vs. Google Play Protect).

---

## License

Released into the public domain under [The Unlicense](LICENSE).
