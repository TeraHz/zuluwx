# Privacy Policy for ZuluWx

**Effective Date:** December 16, 2026  
**Last Updated:** December 16, 2026  
**Application:** ZuluWx — Aviation Weather Reader & Decoder (`com.geodar.zuluwx`)

---

### 1. Overview & Zero-Telemetry Commitment

ZuluWx is an open-source native Android aviation weather reader, code decoder, and pilot study tool.

**ZuluWx does not collect, track, store on developer servers, share, or monetize any personal information, location data, study history, or usage analytics.**

---

### 2. Data We Never Collect

- **No Analytics or Crash SDKs:** ZuluWx contains no Firebase, Google Analytics, Crashlytics, Sentry, or third-party telemetry libraries.
- **No Advertising or Ad Identifiers:** ZuluWx displays no advertisements and explicitly strips `com.google.android.gms.permission.AD_ID` at build time.
- **No GPS or Location Tracking:** ZuluWx requests zero location permissions (`ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` are not requested and are stripped from the merged manifest). You choose your pinned airport ICAO codes manually.
- **No User Accounts or Developer Servers:** We operate no backend accounts, relays, or cloud databases.

---

### 3. Direct Public-Domain Weather Requests & On-Device Storage

- **Direct NOAA Aviation Weather Center HTTPS Connection:** Live weather observations and forecasts (METAR, TAF, PIREP, AIRMET/SIGMET) are fetched directly over encrypted TLS (`cleartextTrafficPermitted="false"`) from the public-domain U.S. National Weather Service Aviation Weather Center API (`https://aviationweather.gov/api/data/`).
- **App Updates:** Google Play installations query the standard Google Play In-App Updates API solely to check for newer app versions. Non-Play installations (or manual update checks) query GitHub's public release endpoint (`https://api.github.com/repos/TeraHz/zuluwx/releases/latest`) over HTTPS.
- **On-Device Storage & Cloud Backup Disabled (`android:allowBackup="false"`):** Pinned stations, appearance preferences, cached weather strings, and spaced-repetition flashcard progress are stored strictly inside protected local application storage on your device. Android Cloud Auto-Backup and device-transfer extraction are disabled (`android:allowBackup="false"`).
- **Zero-Permission Portable JSON Backup:** When you choose **Export JSON** or **Import JSON** in Settings, ZuluWx reads or writes only the single file you select through Android's system Storage Access Framework picker — requiring zero storage permissions.

---

### 4. Device Permissions

ZuluWx requests only minimal permissions:
- **`android.permission.INTERNET`:** Used solely to fetch public aviation weather text from `aviationweather.gov` (including user-configured periodic home screen widget refreshes when connected) and to check for user-approved app updates.
- **`android.permission.VIBRATE`:** Used solely for subtle local tactile feedback.

Every release binary is verified automatically in CI using `apkanalyzer manifest print` to guarantee no unwanted permissions or telemetry services enter the compiled APK.

---

### 5. Data Deletion

Because ZuluWx runs no servers, all app data resides solely on your device. Clearing app storage or uninstalling ZuluWx permanently deletes all locally cached weather reports, preferences, and study progress.

---

### 6. Children's Privacy

ZuluWx does not collect personal information from anyone, including children under the age of 13.

---

### 7. Changes to This Policy

Any future updates to this Privacy Policy will be committed to the public open-source repository with an updated date at the top of this document.

---

### 8. Contact

Questions or issues may be submitted via the open-source repository:
- **Repository & Issue Tracker:** https://github.com/TeraHz/zuluwx/issues
