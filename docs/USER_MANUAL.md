# ZuluWx User Manual

## 1. Getting Started & Configuring Your Home Station

Out of the box, **ZuluWx** opens immediately with **KJFK** as your default Home station alongside **KORD**, **KDEN**, and **KLAX** — using bundled offline examples until your device refreshes live observations from NOAA's Aviation Weather Center (`aviationweather.gov`).

- **Add Any Station:** Tap **`+ Station`** (or **`+ Add Station`** in the tablet sidebar) and search by 4-letter ICAO (`KJFK`, `KDXR`, `EGLL`), 3-letter US code (`JFK`, `BOS`), airport name, or city. You can also enter any custom 4-character ICAO code directly.
- **Change Your Home Station:** Select a pinned station and tap **`Set as Home`**, or open **Settings → Home Station & Time**, type any 4-letter ICAO, and tap **`Save`**. Your Home station is also displayed on the ZuluWx Android Home Screen Widget.

---

## 2. Reading Daily Weather (`Weather`)

ZuluWx intentionally avoids dumping every chart and product onto one crowded screen:

1. **Flight Category & Plain-English Trigger:** The top badge (**VFR**, **MVFR**, **IFR**, **LIFR**) states the exact ceiling (AGL) or visibility (SM) threshold that triggered it — and calls out when low `FEW` or `SCT` clouds are *not* ceilings.
2. **Inline Token X-Ray:** Tap any monospace group inside the raw METAR to open a focused explanation card directly underneath. Tap the same group again to collapse it.
3. **Three Essential Cockpit Metrics:**
   - **Wind & Favored Runway:** Shows wind direction/gusts and the best runway's crosswind component. **Tap the Wind tile** to toggle the vector **Runway Wind Compass**.
   - **Temp / Cloud Base:** Shows ambient temperature, dewpoint, and estimated cumulus base AGL (`(Temp − Dewpoint) ÷ 2.5 × 1,000 ft`).
   - **Altimeter & Density Altitude:** Shows barometric setting and computed Density Altitude. **Tap Temp or Altimeter** to toggle the full station performance breakdown (Pressure Altitude, ISA temperature, Density Altitude, and Cloud Base formula).
4. **Focused Product Switcher (`METAR` · `TAF` · `Advisories`):**
   - Switch to **`TAF`** to view the flight-category timeline strip, toggle **`Time: UTC (Z)`** ↔ **`Time: Station Local`**, and review how `FM` (complete replacement), `BECMG` (gradual partial replacement), `TEMPO` (< 1 hr temporary fluctuations), `PROB30/40`, `NSW`, and `WS` (low-level wind shear) evolve.
   - Switch to **`Advisories`** to inspect nearby **PIREPs (`UA`/`UUA`)** and **AIRMETs / SIGMETs**; tap any item to open it in the full X-Ray Decoder.

---

## 3. Interactive X-Ray Decoder (`Decode`)

- **Paste Anything:** Paste any METAR, SPECI, TAF, PIREP, Winds & Temperatures Aloft row (`FB`/`FD`), `!FDC` or aerodrome NOTAM, AIRMET (`SIERRA`, `TANGO`, `ZULU`), or SIGMET.
- **Step-by-Step Arithmetic:** Tap coded groups such as `SLP148`, `SLP982`, `T10111028`, `53018`, or Winds Aloft `731960` to view each step of the decoding calculation.
- **13-Slot METAR Structure:** When viewing a METAR or SPECI, tap **`Report Structure (13 Slots)`** to reveal all 13 standard slots in order. Omitted optional slots appear dimmed — tap any dimmed slot to learn *why* it was omitted.
- **Live Notable Weather & Examples:** Tap **`Live Notable`** to scan active US stations currently reporting thunderstorms, freezing precipitation, low IFR fog, or strong winds, or tap **`Examples`** to browse 100+ offline weather archetypes.
- **Save to Study:** Tap **`Save to Study`** on any token explanation card to queue that code for spaced-repetition review.

---

## 4. Spaced-Repetition & Exam Drills (`Learn`)

- **Flashcards:** Shows one clean card at a time. Think through the meaning and rule, tap **`Reveal Answer`**, and rate **`Again`**, **`Good`**, or **`Easy`**. Weak cards return sooner; mastered cards expand to multi-day intervals.
- **Exam Drills:** Practice multiple-choice written and oral questions targeting classic aviation weather traps (non-ceiling `FEW`/`SCT` layers, `SLP499` vs `SLP500`, `BR` vs `FG`, `AO1` vs `AO2`, `$` maintenance flag, `731960` high-wind aloft decoding, TAF `BECMG` inheritance, and METAR AGL vs PIREP MSL cloud heights).

---

## 5. Appearance, Text Scaling, Widget & Portable Backup (`Settings`)

- **Theme:** Switch anytime between **System**, **White** (crisp daylight readability), **Dark**, and **OLED Black** (`#000000` true-black background for night vision).
- **Text Size:** Choose **Compact**, **Standard**, **Large**, or **Extra Large** to scale all app and weather text smoothly.
- **Home Screen Widget:** Long-press your Android home screen → **Widgets** → pin **ZuluWx Station**. Configure periodic refresh (**Manual**, **30 min**, or **60 min**) in Settings.
- **Portable JSON Backup:** Use **Export JSON** and **Import JSON** to transfer your pinned stations, preferences, and study mastery between devices with zero accounts and zero storage permissions.
