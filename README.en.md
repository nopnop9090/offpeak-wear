# Off-Peak Tracker · Wear OS

<a href="https://notbyhumans.fyi"><picture><source media="(prefers-color-scheme: dark)" srcset="https://notbyhumans.fyi/badges/developed-paper.svg"><source media="(prefers-color-scheme: light)" srcset="https://notbyhumans.fyi/badges/developed-ink.svg"><img src="https://notbyhumans.fyi/badges/developed-ink.svg" width="165" height="54" alt="Developed by AI, not by humans"></picture></a>

[Deutsch](README.md) · **English**

A small Wear OS app for round smartwatches (developed and tested on the Galaxy Watch 8 Classic, Wear OS 6 / API 36) that shows at a glance when **DeepSeek Flash** and **MiniMax LLM** are in their off-peak window – in German or English, with sideload installation and a manual in-app update.

## Screenshots

| Overview | DeepSeek Flash | MiniMax LLM | Week | Settings |
|---|---|---|---|---|
| ![Overview](docs/screenshots/en-overview.png) | ![DeepSeek](docs/screenshots/en-deepseek.png) | ![MiniMax](docs/screenshots/en-minimax.png) | ![Week](docs/screenshots/en-week.png) | ![Settings](docs/screenshots/en-settings.png) |

German UI: see the screenshots in [README.md](README.md).

Another color scheme and time zone (Sunset · UTC): ![Overview Sunset/UTC](docs/screenshots/overview-sunset.png)

## Quick start (sideload)

1. **Prepare the watch:** Settings → About watch → Software → Developer options → turn on **Wireless debugging** and open **“Pair with device”** – the dialog shows a code and IP:port.
2. **Pair & connect** (PC with ADB, same Wi-Fi as the watch):
   ```bash
   adb pair <IP>:<PAIRING-PORT> <6-DIGIT-CODE>
   adb connect <IP>:<PORT>      # port from "Wireless debugging"
   ```
3. **Install:**
   ```bash
   adb install -r offpeak-wear.apk
   ```
4. **Allow in-app updates** (one-time, recommended):
   ```bash
   adb shell appops set io.github.nopnop9090.offpeakwear REQUEST_INSTALL_PACKAGES allow
   ```
5. **Launch:** watch app menu → **Off-Peak Tracker** (or `adb shell am start -n io.github.nopnop9090.offpeakwear/.MainActivity`). Swipe left/right between pages; color scheme, language, time zone and the update check are on the fifth page.

## Features

- **5 swipeable pages** (HorizontalPager, page dots at the bottom):
  1. **Overview** – dual ring (outer DeepSeek, inner MiniMax) with a 24 h profile, current time in the selected time zone and both status lines.
  2. **DeepSeek Flash** – 24 h ring (peak red, off-peak green), large status, countdown to the next switch and target status with time; on Chinese holidays the title changes to “HOLIDAY”.
  3. **MiniMax LLM** – 24 h ring (off-peak green, standard amber), status + countdown.
  4. **Week** – rolling 7 days × 24 h bar grid, DeepSeek/MiniMax toggle, current day and current hour marked, holidays outlined in gold.
  5. **Settings** – color scheme, language, time zone, “Keep screen on”, manual update check, upcoming holidays, data note.
- **Bilingual (German/English)**: Under **Language** choose **Auto** (follows the watch system language: German if it starts with “de”, English otherwise), or fix **Deutsch** / **English**. Applies to all pages, status and holiday texts as well as update and error messages; the choice is saved.
- **4 color schemes**: Night Blue (Nachtblau), Ocean (Ozean), Emerald (Smaragd), Sunset (switchable instantly, saved).
- **4 time zone views**: Local (with abbreviation such as CET/CEST), PST (UTC−8), Beijing (UTC+8), UTC.
- **Manual update check**: queries the latest GitHub release, downloads the APK to the watch and hands it to the system installer.
- Settings (color scheme, language, time zone, display) are stored locally on the watch (SharedPreferences).
- No trackers, no analytics, no account. The network is only used for the update check/download.

## Times & data

| Provider | Rule | Window (UTC) | Beijing | PST |
|---|---|---|---|---|
| DeepSeek Flash | Peak Mon–Fri, except Chinese public holidays (Beijing date); otherwise off-peak with 50 % discount | Peak 01:00–04:00 & 06:00–10:00 | Peak 09:00–12:00 & 14:00–18:00 | Peak Sun–Thu 17:00–20:00 & 22:00–02:00 |
| MiniMax LLM (M4, M3.1 Flash, M3) | Off-peak daily, 0.5× subscription quota (MiniMax Code only, no credits), no weekend/holiday rule | Off-peak 15:00–01:00 | Off-peak 23:00–09:00 | Off-peak 07:00–17:00 |

DeepSeek Flash prices (USD / 1M tokens): off-peak 0.003 / 0.15 / 0.60 (cache hit / miss / output), peak 0.006 / 0.30 / 1.20.

Chinese public holidays (State Council of the PRC, hard-coded in the app):

- **2026**: 元旦 New Year 1.1.–3.1. · 春节 Spring Festival 15.2.–23.2. · 清明 Qingming 4.4.–6.4. · 劳动节 Labor Day 1.5.–5.5. · 端午 Dragon Boat 19.6.–21.6. · 中秋 Mid-Autumn 25.9.–27.9. · 国庆 National Day 1.10.–7.10.
- **2027**: 元旦 New Year 1.1.–3.1. · 春节 Spring Festival 5.2.–13.2. · 清明 Qingming 3.4.–5.4. · 劳动节 Labor Day 1.5.–5.5. · 端午 Dragon Boat 9.6. · 中秋 Mid-Autumn 15.9. · 国庆 National Day 1.10.–7.10.

The holidays are stored as a list in `app/src/main/java/io/github/nopnop9090/offpeakwear/OffPeak.kt` (`CN_HOLIDAYS`); no dates are entered for 2028+ yet (the app then behaves like on normal weekdays). The logic is taken 1:1 from the web version (<https://tpja6vmz08q7v.space.minimax.io>) and covered by unit tests.

## Sideload: prerequisites & details

Prerequisite: ADB on the PC, watch and PC on the same Wi-Fi, and on the watch **Settings → About watch → Software → Developer options → Wireless debugging** enabled.

```bash
# 1) Pairing (first time only; code + IP:port shown by the "Pair with device" dialog)
adb pair <IP>:<PAIRING-PORT> <6-DIGIT-CODE>

# 2) Connect (port is listed under "Wireless debugging")
adb connect <IP>:<PORT>
adb devices

# 3) Install (APK from GitHub Releases, file e.g. offpeak-wear.apk)
adb install -r offpeak-wear.apk

# 4) Alternatively launch directly
adb shell am start -n io.github.nopnop9090.offpeakwear/.MainActivity
```

The app then appears in the watch app menu as **Off-Peak Tracker**.

## Updates

- **Settings → Update → “Check for update”**: the app queries `https://api.github.com/repos/nopnop9090/offpeak-wear/releases/latest` and compares `tag_name` numerically with its own version.
- If a newer release exists: **“Download & install”** downloads `offpeak-wear.apk` into the app directory (with a progress bar), then **“Open installer”** opens the watch system installer.
- **Grant the install permission once (recommended):** Wear OS 6 / One UI Watch (Galaxy Watch 8 Classic) has no visible “Install unknown apps” switch in the watch settings – the settings intent opened by the app ends up on “Advanced” there. So that the in-app installer starts directly, run once after the first ADB install:

  ```bash
  adb shell appops set io.github.nopnop9090.offpeakwear REQUEST_INSTALL_PACKAGES allow
  ```

  After that “Open installer” shows the system installer directly (“Do you want to update this app?” → “Update”). Tested: in-app update from 0.9.0 to 1.0.0 on the Galaxy Watch 8 Classic. Without this step (or if your firmware offers the switch in the settings) the app reports the missing permission; otherwise install the release APK via `adb install -r` as described above.
- Updates only work with the same signing key: the release APKs in this repo are signed with the maintainer's key. A self-built APK (different key) cannot update the official APK – uninstall first in that case.

| Update check (live on the watch) | Installer confirmation |
|---|---|
| ![Update check](docs/screenshots/en-update-check.png) | ![Installer](docs/screenshots/update-installer.png) |

(The installer dialog follows the watch system language – German on the test watch.)

### Release conventions (for new versions)

- Tag: `v<MAJOR>.<MINOR>.<PATCH>` (e.g. `v1.1.0`), published as the **Latest Release**.
- Asset: `offpeak-wear.apk` (the app prefers this name, otherwise takes the first `.apk` asset).
- Bump the version in the build: `versionCode` and `versionName` in `app/build.gradle.kts` (or via `-PversionCodeOverride=… -PversionNameOverride=…`).

## Build

Prerequisites: JDK 17+ (tested with JDK 21), Android SDK Platform 34 + Build-Tools 34.0.0, `ANDROID_HOME` set or `local.properties` with `sdk.dir=…`. The Gradle wrapper downloads Gradle 8.11.1 itself.

```bash
./gradlew testReleaseUnitTest      # logic tests (windows, holidays, time zones, countdown, versions, language/translations)
./gradlew assembleRelease          # signed release APK -> app/build/outputs/apk/release/app-release.apk
```

**Signing**: without `keystore.properties` in the project root an unsigned release APK is produced. For your own signed builds:

```properties
# keystore.properties (do not commit!)
storeFile=keystore/offpeak-release.jks
storePassword=…
keyAlias=offpeak
keyPassword=…
```

```bash
keytool -genkeypair -v -keystore keystore/offpeak-release.jks -storetype PKCS12 \
  -alias offpeak -keyalg RSA -keysize 2048 -validity 10950
```

`keystore.properties`, `keystore/`, `*.jks` and `local.properties` are in `.gitignore` – they must never be committed.

**Optional Gradle properties** (for test builds):

| Property | Effect |
|---|---|
| `-PupdateRepo=owner/repo` | different GitHub repo for the update check (default `nopnop9090/offpeak-wear`) |
| `-PupdateApiBase=http://127.0.0.1:8765` | different API base (e.g. local test server via `adb reverse tcp:8765 tcp:8765`) |
| `-PversionNameOverride=0.9.0-test` | different `versionName` |
| `-PversionCodeOverride=1` | different `versionCode` (must be > 0) |

## Project structure

```
app/src/main/java/io/github/nopnop9090/offpeakwear/
  MainActivity.kt   ComponentActivity + SharedPreferences
  OffPeak.kt        time logic: windows, holidays, time zones, countdown
  Strings.kt        DE/EN translations, language resolution (Auto/Deutsch/English)
  Theme.kt          color schemes (Palette/Palettes)
  Ui.kt             Compose UI: pager, rings, week grid, settings, update flow
  Updater.kt        GitHub release check, APK download, installer hand-off
app/src/test/java/.../OffPeakTest.kt   unit tests
app/src/main/res/…                     manifest resources, theme, launcher icon, FileProvider paths
```

Tech: Kotlin 2.0.21, AGP 8.7.3, Jetpack Compose (BOM 2024.10.01, Foundation + Material 3 Text), no Wear Compose dependency needed; `minSdk 30`, `targetSdk 34`, `compileSdk 34`.

## Privacy

- No data is sent to third parties, except that the update check/download contacts the configured GitHub API (default: `api.github.com`).
- No accounts, identifiers or usage data are collected; settings are stored only locally on the watch.

## Notes

- The off-peak rules, prices and holiday dates are information from the providers or the Chinese State Council (as of December 2026) and may change – the official sources are authoritative:
  - DeepSeek: <https://api-docs.deepseek.com/quick_start/pricing>
  - MiniMax: official off-peak/quota notes (M4, M3.1 Flash, M3)
- No claim to completeness or timeliness; use at your own risk.

## License

[MIT](LICENSE) © 2026 Off-Peak Tracker contributors
