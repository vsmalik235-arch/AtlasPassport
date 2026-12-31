<p align="center">
  <img src="docs/social-banner.png" alt="AtlasPassport V2 — Offline-First Android World Map, Navigator & Travel Journal" width="100%" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/version-v2.2.0-155364?style=flat-square" alt="Version v2.2.0" />
  <img src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=android&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/MapLibre-11.11.0-0B2536?style=flat-square" alt="MapLibre Native" />
  <img src="https://img.shields.io/badge/API_Cost-Zero_Paid_APIs-15803D?style=flat-square" alt="Zero Paid APIs" />
  <img src="https://img.shields.io/badge/License-Unlicense-C89B3C?style=flat-square" alt="Public Domain" />
</p>

# AtlasPassport V2

An **offline-first Android World Map, Navigator & Travel Journal** (`v2.2.0`) built with Kotlin, Jetpack Compose, Material 3, Hilt, Room, WorkManager, Coil, and MapLibre Native.

Every map tile, search query, POI lookup, travel guide, landmark photo, and route runs on **free, open-source APIs** — zero API keys, zero billing accounts, zero telemetry.

---

## Highlights (`v2.2.0`)

- **Google Maps–Style Map & Multi-Source Local Search:**
  - Floating search bar queries **local saved trips & cached POIs**, **Overpass live name search** (30 km radius around GPS or map center), **proximity-biased Photon**, and **bounded + global Nominatim** concurrently — surfacing local farmhouses, shops, workshops, offices, homestays, and resorts instead of distant cities.
  - **Paste Coordinates & Map Pins:** Paste raw GPS coordinates (`16.7050, 74.2433`), `geo:` URIs, or shared Google Maps / OpenStreetMap links straight into the search bar to resolve, reverse-geocode, and route locally.
  - **Add Unlisted Local Places Offline:** Long-press anywhere on the map (auto reverse-geocoded) or tap **Add "\<name\>" on this map** from the search dropdown to save custom farmhouses, shops, or landmarks to Room for permanent offline search and navigation.
  - **`Search area`** Overpass discovery covering 6 POI categories plus `farm_stay`, `resort`, `motel`, `building=farmhouse`, `craft=*`, and `office=*`.
  - **Optional External Map Handoff:** One-tap *"Look up in another map app"* row when you explicitly want to check proprietary listings.
  - **Style Switcher:** Toggle between OpenFreeMap **Liberty**, **Bright**, and **Dark** styles.
- **Multi-Mode Directions & World Map:**
  - **Drive / Walk / Cycle** routing via OSRM (`steps=true`) with distance, ETA, expandable turn-by-turn steps, Follow mode, and cached polyline / straight-line offline fallback.
  - **Globe / World View** framing global destinations connected by curved dashed gold great-circle arcs.
- **Offline-First & 12 km Area Pack Downloader:**
  - Room (`AtlasDatabase`, v2 with non-destructive `MIGRATION_1_2`) serves as the single source of truth across 5 tables (`travel_places`, `local_pois`, `timeline_entries`, `passport_stamps`, `cached_routes`).
  - Marking a place as `CURRENT_TRAVEL` launches `DownloadAreaPackWorker` (foreground `dataSync` notification) to cache 12 km of MapLibre offline vector tiles, all 6 POI categories, and Wikivoyage/Wikipedia travel guidelines.
- **Unique High-Contrast Landmark Passport Stamps (`v2.1.0`):**
  - Renders every stamp on a warm ivory passport-paper seal with jewel-toned inks and a crisp date banner for sharp readability in both Light and Dark Mode.
  - 3-tier `StampPhotoFetcher` places a circular landmark photo inside each stamp (from your attached travel photos first, then scored Wikipedia Search & GPS GeoSearch filtering out flags/logos/unrelated matches), plus custom **Landmark Photo** and **My Photo** controls.
  - Dedicated vector emblems (including `ic_stamp_temple` and `ic_stamp_skyline`) and region/country-aware iconic place matching.
- **Chronological Timeline & Safe Photo Storage:**
  - Attach photos via Android Photo Picker or Camera (`FileProvider`), compressed into `filesDir/travel_photos/` with EXIF date/GPS extraction.
- **Atlas Shield (Local Security & Media Guard):**
  - Foreground-only GPS (`ACCESS_BACKGROUND_LOCATION` not declared), HTTPS-only `network_security_config.xml`, `allowBackup="false"`, OkHttp logging `Level.NONE`, safe Overpass regex escaping, and magic-byte/size/canonical-path media validation (`AtlasSecurityGuard`).
- **Minimal Adaptive App Icon (`v2.2.0`):**
  - Warm editorial passport-cream background with a deep forest-teal compass medallion, champagne-gold calibration ring, tilted coral/ivory needle, and matching Material You monochrome icon.

---

## Architecture

```mermaid
flowchart LR
    UI["Jetpack Compose UI\n(Map · Trips · Timeline · Passport)"]
    VM["Hilt ViewModels\n(StateFlow)"]
    REPO["Offline-First Repositories\n(Place · Poi · Route · Stamp · Timeline)"]
    ROOM["Room Database v2\n(Single Source of Truth)"]
    WM["WorkManager\n(Area Pack & Pending Sync)"]
    API["Free Open APIs\n(OpenFreeMap · Photon · Nominatim\nOverpass · Wikivoyage · Wikipedia · OSRM)"]

    UI --> VM --> REPO
    REPO <--> ROOM
    WM --> REPO
    REPO <--> API
```

---

## Free APIs Used

| Purpose | API |
|---|---|
| Vector Map Tiles & Offline Packs | [OpenFreeMap](https://openfreemap.org/) (`liberty` / `bright` / `dark`) |
| Geocoding & Reverse Geocoding | [Photon](https://photon.komoot.io/api/) + [Nominatim](https://nominatim.openstreetmap.org/) |
| Local POIs & Live Name Search | [Overpass API](https://overpass-api.de/api/interpreter) |
| Travel Guides & Landmark Photos | [Wikivoyage](https://en.wikivoyage.org/w/api.php) & [Wikipedia](https://en.wikipedia.org/w/api.php) |
| Routing & Turn-by-Turn Steps | [OSRM Public API](https://router.project-osrm.org/) (with offline fallback) |

Requests use an anonymous `User-Agent` header and never include personal identifiers.

> **Travel tip for mainland China:** GPS and OpenStreetMap/OpenFreeMap tiles both use WGS-84 coordinates, though online APIs may be slow or blocked — download each destination's 12 km offline pack before flying.

---

## Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose, Coil
- **DI & Background Work:** Hilt, `HiltWorkerFactory`, WorkManager, Coroutines & Flow
- **Storage & Media:** Room (schema v1 & v2 exported in `app/schemas/`), `ExifInterface`, app-scoped internal storage
- **Networking:** Retrofit 2, OkHttp 4 (`Level.NONE`), `kotlinx.serialization`
- **Maps & Location:** MapLibre Native (`11.11.0`), Play Services Location (foreground-only)
- **Testing & Quality:** JUnit 4, Robolectric, Coroutines Test, MockK, Turbine — **31/31 unit tests passing, 0 lint errors**

---

## Build & Test

Requires JDK 17+ and Android SDK 35 (`minSdk = 26`, `targetSdk = 35`).

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

---

## Security & Privacy

See [SECURITY.md](SECURITY.md) for the full threat model and Android sandbox notes. Zero developer servers, telemetry, analytics, or ad SDKs.

## License

Released into the public domain under [The Unlicense](LICENSE).
