# ZuluWx

**Calm, zero-telemetry native Android aviation weather reader, interactive X-Ray code decoder, and pilot study companion.**

- **Package ID:** `com.geodar.zuluwx`
- **License:** `GPL-3.0-or-later`
- **Stack:** 100% Native Kotlin (`2.2.x`) · Jetpack Compose Material 3 (`1.5.x`, BOM `2026.11.01`) · Adaptive Navigation & Split Panes · Glance Widget · Room (KSP) · DataStore · OkHttp · Gradle `9.6` + AGP `9.5.3` (Built-in Kotlin)

---

## Highlights

1. **Focused Daily Weather Reader (`:feature:reader`)**
   - Starts out of the box with `KJFK` as default Home station and is configurable to any ICAO airport worldwide.
   - Keeps the raw METAR/SPECI front and center with progressive disclosure: tap any group for an inline plain-English breakdown, tap the Wind tile for a vector `Canvas` runway wind/crosswind compass, or switch cleanly to the visual TAF timeline (`UTC` ↔ station local time) or nearby PIREPs and AIRMET/SIGMET advisories.
2. **Interactive X-Ray Decoder (`:feature:decoder`)**
   - Auto-detects and tokenizes **METAR/SPECI** (including 100% of US `RMK` remarks with step-by-step arithmetic for `SLPxxx`, `TsnTTTsnDDD`, `1`/`2`/`4` temperature extremes, `5appp` pressure tendency, `PK WND`, `WSHFT FROPA`, precip begin/end, standing lenticular `ACSL`/`CCSL`, sensor flags, and `$`), **TAF** (`FM`, `BECMG`, `TEMPO`, `PROB30/40`, `NSW`, `WS`), **PIREP** (`UA`/`UUA`), **Winds & Temps Aloft** (`9900`, `51–86` `+100 kt` rule, elevation omissions, `>24,000 ft` implicit minus), **NOTAMs** (`!FDC` and aerodrome), and **AIRMETs / SIGMETs** (`SIERRA`, `TANGO`, `ZULU`, Convective SIGMET).
   - Collapsible **13-Slot METAR Structure** view explaining *why* omitted optional slots are absent.
3. **Offline Study & Written Exam Drills (`:feature:trainer`)**
   - Single-card spaced-repetition flashcard scheduler + scenario-based written/oral exam drills + 105 bundled offline weather reports for 100% Airplane Mode operation.
4. **Clean White, Slate Dark & Pure Black OLED + Live Text Scaling (`:app`)**
   - Dedicated `#FFFFFF` White, Slate Dark, and `#000000` Pure Black OLED modes plus `Compact` (`90%`), `Standard` (`100%`), `Large` (`115%`), and `Extra Large` (`130%`) text scaling.
5. **Zero-Telemetry Privacy & Automated APK Audit**
   - Direct HTTPS requests solely to `https://aviationweather.gov/api/data/` (plus Google Play In-App Updates or GitHub Releases direct-APK update check).
   - `android:allowBackup="false"`, zero location/storage/ad permissions, and automated `apksigner` + `apkanalyzer` manifest auditing on every release build.

---

## Architecture

| Module | Type | Responsibility |
| :--- | :--- | :--- |
| `:core:parser` | Pure Kotlin JVM | Tokenizers, ASTs, 13-slot METAR grammar, US `RMK` math, TAF/PIREP/Winds Aloft/NOTAM/Advisory decoders, cockpit math, spaced-repetition scheduler, 105-report golden corpus |
| `:core:data` | Android Library | Bundled offline airport/runway catalog, Room cache & mastery DB (KSP), DataStore preferences, NOAA AWC OkHttp TLS client, portable JSON backup |
| `:feature:reader` | Compose Library | Calm station reader, inline token inspector, vector runway wind compass, visual TAF timeline |
| `:feature:decoder` | Compose Library | Paste-anything X-Ray sandbox, collapsible 13-slot structure inspector, live notable weather picker |
| `:feature:trainer` | Compose Library | Single-card spaced-repetition flashcards & written-exam trap drills |
| `:feature:widget` | Glance Library | Jetpack Glance Material 3 home screen widget + constrained `WorkManager` refresh |
| `:app` | Android App | Adaptive phone/tablet shell, White/Dark/OLED theme + font scaling, SAF backup, dual Play/GitHub updater, R8 shrinking & fail-closed signing |

---

## Building, Testing & Auditing Locally

```bash
# Run JUnit 5 + Robolectric test suites across 3 timezones
for tz in UTC America/Los_Angeles Asia/Tokyo; do
  TZ=$tz ./gradlew :core:parser:test testDebugUnitTest -Duser.timezone=$tz
done

# Run Android Lint release check
./gradlew lintRelease

# Regenerate high-res Play Store screenshots, 512x512 icon, and 1024x500 feature graphic via Roborazzi
./gradlew :app:recordRoborazziDebug --tests "com.geodar.zuluwx.screenshots.StoreAssetsRoborazziTest" -Dzuluwx.recordAssets=true

# Build & audit signed production release (.aab + .apk + SHA256SUMS.txt)
# Requires ZULUWX_KEYSTORE_FILE, ZULUWX_KEYSTORE_PASSWORD, ZULUWX_KEY_ALIAS, ZULUWX_KEY_PASSWORD
./scripts/build-release.sh
```

## Versioning & Play Store Automation

```bash
# Atomically bump version.properties (patch | minor | major | X.Y.Z)
node scripts/bump-version.mjs patch

# Validate store listing copy & image assets locally
node scripts/publish-store-listing.mjs --validate-only

# Publish signed .aab + R8 mapping.txt to Google Play (requires clean git tree + green 3-TZ GitHub CI)
node scripts/publish-play-store.mjs --track internal --notes "Initial release"
```

---

## Disclaimer

ZuluWx is an educational and situational-awareness utility. Do not rely on it as a sole source for flight planning or in-flight navigation; always obtain an official preflight weather briefing prior to flight.
