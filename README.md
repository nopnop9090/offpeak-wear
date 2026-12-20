# Off-Peak Tracker · Wear OS

<a href="https://notbyhumans.fyi"><picture><source media="(prefers-color-scheme: dark)" srcset="https://notbyhumans.fyi/badges/developed-paper.svg"><source media="(prefers-color-scheme: light)" srcset="https://notbyhumans.fyi/badges/developed-ink.svg"><img src="https://notbyhumans.fyi/badges/developed-ink.svg" width="165" height="54" alt="Developed by AI, not by humans"></picture></a>

**Deutsch** · [English](README.en.md)

Kleine Wear-OS-App für runde Smartwatches (entwickelt und getestet auf der Galaxy Watch 8 Classic, Wear OS 6 / API 36), die auf einen Blick zeigt, wann **DeepSeek Flash** und **MiniMax LLM** im Off-Peak-Fenster laufen – auf Deutsch oder Englisch, mit Sideload-Installation und manuellem In-App-Update.

## Screenshots

| Übersicht | DeepSeek Flash | MiniMax LLM | Woche | Einstellungen |
|---|---|---|---|---|
| ![Übersicht](docs/screenshots/overview.png) | ![DeepSeek](docs/screenshots/deepseek.png) | ![MiniMax](docs/screenshots/minimax.png) | ![Woche](docs/screenshots/week.png) | ![Einstellungen](docs/screenshots/settings.png) |

Englische Oberfläche (Einstellungen → Sprache → English):

| Übersicht | DeepSeek Flash | MiniMax LLM | Woche | Einstellungen |
|---|---|---|---|---|
| ![Overview](docs/screenshots/en-overview.png) | ![DeepSeek](docs/screenshots/en-deepseek.png) | ![MiniMax](docs/screenshots/en-minimax.png) | ![Week](docs/screenshots/en-week.png) | ![Settings](docs/screenshots/en-settings.png) |

Anderes Farbschema und Zeitzone (Sunset · UTC): ![Übersicht Sunset/UTC](docs/screenshots/overview-sunset.png)

## Kurzanleitung (Sideload)

1. **Uhr vorbereiten:** Einstellungen → Info über die Uhr → Software → Entwickleroptionen → **Drahtloses Debugging** einschalten und **„Mit Gerät koppeln"** öffnen – der Dialog zeigt Code und IP:Port.
2. **Koppeln & verbinden** (PC mit ADB, gleiches WLAN wie die Uhr):
   ```bash
   adb pair <IP>:<PAIRING-PORT> <6-STELLIGER-CODE>
   adb connect <IP>:<PORT>      # Port aus "Drahtloses Debugging"
   ```
3. **Installieren:**
   ```bash
   adb install -r offpeak-wear.apk
   ```
4. **In-App-Updates erlauben** (einmalig, empfohlen):
   ```bash
   adb shell appops set io.github.nopnop9090.offpeakwear REQUEST_INSTALL_PACKAGES allow
   ```
5. **Starten:** App-Menü der Uhr → **Off-Peak Tracker** (oder `adb shell am start -n io.github.nopnop9090.offpeakwear/.MainActivity`). Mit Wischgesten nach links/rechts durch die Seiten wechseln; Farbschema, Sprache, Zeitzone und Update-Check liegen auf der fünften Seite.

## Features

- **5 swipebare Seiten** (HorizontalPager, `HorizontalPager`-Punkte unten):
  1. **Übersicht** – Doppel-Ring (außen DeepSeek, innen MiniMax) mit 24 h-Profil, aktueller Uhrzeit in der gewählten Zeitzone und beiden Statuszeilen.
  2. **DeepSeek Flash** – 24 h-Ring (Peak rot, Off-Peak grün), großer Status, Countdown bis zum nächsten Wechsel und Ziel-Status mit Uhrzeit; an chinesischen Feiertagen wechselt der Titel auf „Feiertag".
  3. **MiniMax LLM** – 24 h-Ring (Off-Peak grün, Standard amber), Status + Countdown.
  4. **Woche** – rollende 7 Tage × 24 h als Balkenraster, Umschalter DeepSeek/MiniMax, aktueller Tag und aktuelle Stunde markiert, Feiertage gold umrandet.
  5. **Einstellungen** – Farbschema, Sprache, Zeitzone, „Display an halten", manueller Update-Check, nächste Feiertage, Datenhinweis.
- **Zweisprachig (Deutsch/Englisch)**: In den Einstellungen unter **Sprache** wählbar: **Auto** folgt der Systemsprache der Uhr (Deutsch, wenn die Gerätesprache mit „de" beginnt, sonst Englisch), oder fest **Deutsch** / **English**. Gilt für alle Seiten, Status- und Feiertagstexte sowie Update- und Fehlermeldungen; die Auswahl bleibt gespeichert.
- **4 Farbschemata**: Nachtblau, Ozean, Smaragd, Sunset (sofort umschaltbar, wird gespeichert).
- **4 Zeitzonen-Ansichten**: Lokal (mit Kürzel wie MEZ/MESZ), PST (UTC−8), Beijing (UTC+8), UTC.
- **Manueller Update-Check**: prüft die neueste GitHub-Release, lädt das APK auf die Uhr und übergibt es an den System-Installer.
- Einstellungen (Farbschema, Sprache, Zeitzone, Display) bleiben lokal auf der Uhr gespeichert (SharedPreferences).
- Keine Tracker, keine Analytics, kein Konto. Netzwerk wird ausschließlich beim Update-Check/Download verwendet.

## Zeiten & Daten

| Anbieter | Regel | Fenster (UTC) | Beijing | PST |
|---|---|---|---|---|
| DeepSeek Flash | Peak Mo–Fr, außer chinesische Feiertage (Beijing-Datum); sonst Off-Peak mit 50 % Rabatt | Peak 01:00–04:00 & 06:00–10:00 | Peak 09:00–12:00 & 14:00–18:00 | Peak So–Do 17:00–20:00 & 22:00–02:00 |
| MiniMax LLM (M4, M3.1 Flash, M3) | Off-Peak täglich, 0,5× Subscription-Quota (nur MiniMax Code, keine Credits), keine Feiertags-/Wochenendregel | Off-Peak 15:00–01:00 | Off-Peak 23:00–09:00 | Off-Peak 07:00–17:00 |

Preise DeepSeek Flash (USD / 1M Tokens): Off-Peak 0.003 / 0.15 / 0.60 (Cache hit / miss / output), Peak 0.006 / 0.30 / 1.20.

Chinesische Feiertage (Staatsrat der VR China, in der App fest hinterlegt):

- **2026**: 元旦 1.1.–3.1. · 春节 15.2.–23.2. · 清明 4.4.–6.4. · 劳动节 1.5.–5.5. · 端午 19.6.–21.6. · 中秋 25.9.–27.9. · 国庆 1.10.–7.10.
- **2027**: 元旦 1.1.–3.1. · 春节 5.2.–13.2. · 清明 3.4.–5.4. · 劳动节 1.5.–5.5. · 端午 9.6. · 中秋 15.9. · 国庆 1.10.–7.10.

Die Feiertage sind als Liste in `app/src/main/java/io/github/nopnop9090/offpeakwear/OffPeak.kt` (`CN_HOLIDAYS`) hinterlegt; für 2028+ sind noch keine Termine eingetragen (die App verhält sich dann wie an normalen Wochentagen). Die Logik ist 1:1 aus der Web-Version (<https://tpja6vmz08q7v.space.minimax.io>) übernommen und durch Unit-Tests abgedeckt.

## Sideload: Voraussetzungen & Details

Voraussetzung: ADB auf dem PC, Uhr und PC im selben WLAN, auf der Uhr **Einstellungen → Info über die Uhr → Software → Entwickleroptionen → Drahtloses Debugging** aktiviert.

```bash
# 1) Pairing (nur beim ersten Mal; Code + IP:Port zeigt der Dialog "Mit Gerät koppeln")
adb pair <IP>:<PAIRING-PORT> <6-STELLIGER-CODE>

# 2) Verbinden (Port steht unter "Drahtloses Debugging")
adb connect <IP>:<PORT>
adb devices

# 3) Installieren (APK aus GitHub Releases, Datei z. B. offpeak-wear.apk)
adb install -r offpeak-wear.apk

# 4) Alternativ direkt starten
adb shell am start -n io.github.nopnop9090.offpeakwear/.MainActivity
```

Die App erscheint danach im App-Menü der Uhr als **Off-Peak Tracker**.

## Updates

- **Einstellungen → Update → „Nach Update suchen"**: Die App fragt `https://api.github.com/repos/nopnop9090/offpeak-wear/releases/latest` ab und vergleicht den `tag_name` numerisch mit der eigenen Version.
- Ist ein neueres Release da: **„Laden & installieren"** lädt `offpeak-wear.apk` ins App-Verzeichnis (mit Fortschrittsbalken), anschließend öffnet **„Installer öffnen"** den System-Installer der Uhr.
- **Installationsberechtigung einmalig erlauben (empfohlen):** Wear OS 6 / One UI Watch (Galaxy Watch 8 Classic) bietet in den Uhr-Einstellungen keinen sichtbaren Schalter „Unbekannte Apps installieren" – der von der App aufgerufene Einstellungs-Intent landet dort auf „Erweitert". Damit der In-App-Installer direkt startet, nach der ersten ADB-Installation einmalig:

  ```bash
  adb shell appops set io.github.nopnop9090.offpeakwear REQUEST_INSTALL_PACKAGES allow
  ```

  Danach zeigt „Installer öffnen" direkt den System-Installer („Möchtest du diese App aktualisieren?" → „Aktualisieren"). Getestet: In-App-Update von 0.9.0 auf 1.0.0 auf der Galaxy Watch 8 Classic. Ohne diesen Schritt (oder wenn deine Firmware den Schalter in den Einstellungen anbietet) weist die App auf die fehlende Berechtigung hin; notfalls das Release-APK wie oben per `adb install -r` einspielen.
- Updates funktionieren nur mit gleichem Signaturschlüssel: Die Release-APKs aus diesem Repo sind mit dem Schlüssel des Maintainers signiert. Ein selbst gebautes APK (anderer Schlüssel) kann das offizielle APK nicht aktualisieren – dann vorher deinstallieren.

| Update-Check (live auf der Uhr) | Installer-Bestätigung |
|---|---|
| ![Update-Check](docs/screenshots/update-check.png) | ![Installer](docs/screenshots/update-installer.png) |

### Release-Konventionen (für neue Versionen)

- Tag: `v<MAJOR>.<MINOR>.<PATCH>` (z. B. `v1.0.0`), als **Latest Release** veröffentlichen.
- Asset: `offpeak-wear.apk` (die App bevorzugt diesen Namen, nimmt sonst das erste `.apk`-Asset).
- Version im Build hochziehen: `versionCode` und `versionName` in `app/build.gradle.kts` (oder per `-PversionCodeOverride=… -PversionNameOverride=…`).

## Build

Voraussetzungen: JDK 17+ (getestet mit JDK 21), Android SDK Platform 34 + Build-Tools 34.0.0, `ANDROID_HOME` gesetzt oder `local.properties` mit `sdk.dir=…`. Der Gradle-Wrapper lädt Gradle 8.11.1 selbst.

```bash
./gradlew testReleaseUnitTest      # Logik-Tests (Fenster, Feiertage, Zeitzonen, Countdown, Versionen, Sprache/Übersetzungen)
./gradlew assembleRelease          # signiertes Release-APK -> app/build/outputs/apk/release/app-release.apk
```

**Signierung**: Ohne `keystore.properties` im Projektwurzelverzeichnis entsteht ein unsigniertes Release-APK. Für eigene signierte Builds:

```properties
# keystore.properties (nicht einchecken!)
storeFile=keystore/offpeak-release.jks
storePassword=…
keyAlias=offpeak
keyPassword=…
```

```bash
keytool -genkeypair -v -keystore keystore/offpeak-release.jks -storetype PKCS12 \
  -alias offpeak -keyalg RSA -keysize 2048 -validity 10950
```

`keystore.properties`, `keystore/`, `*.jks` und `local.properties` sind in `.gitignore` – sie dürfen nie ins Repo.

**Optionale Gradle-Properties** (für Test-Builds):

| Property | Wirkung |
|---|---|
| `-PupdateRepo=owner/repo` | anderes GitHub-Repo für den Update-Check (Default `nopnop9090/offpeak-wear`) |
| `-PupdateApiBase=http://127.0.0.1:8765` | andere API-Basis (z. B. lokaler Testserver via `adb reverse tcp:8765 tcp:8765`) |
| `-PversionNameOverride=0.9.0-test` | abweichender `versionName` |
| `-PversionCodeOverride=1` | abweichender `versionCode` (muss > 0 sein) |

## Projektstruktur

```
app/src/main/java/io/github/nopnop9090/offpeakwear/
  MainActivity.kt   ComponentActivity + SharedPreferences
  OffPeak.kt        Zeitlogik: Fenster, Feiertage, Zeitzonen, Countdown
  Strings.kt        Übersetzungen DE/EN, Sprachauflösung (Auto/Deutsch/English)
  Theme.kt          Farbschemata (Palette/Palettes)
  Ui.kt             Compose-UI: Pager, Ringe, Wochenraster, Einstellungen, Update-Flow
  Updater.kt        GitHub-Release-Check, APK-Download, Installer-Übergabe
app/src/test/java/.../OffPeakTest.kt   Unit-Tests
app/src/main/res/…                     Manifest-Ressourcen, Theme, Launcher-Icon, FileProvider-Pfade
```

Technik: Kotlin 2.0.21, AGP 8.7.3, Jetpack Compose (BOM 2024.10.01, Foundation + Material 3 Text), keine Wear-Compose-Abhängigkeit nötig; `minSdk 30`, `targetSdk 34`, `compileSdk 34`.

## Datenschutz

- Es werden keine Daten an Dritte gesendet, außer der Update-Check/Download kontaktiert die konfigurierte GitHub-API (Standard: `api.github.com`).
- Es werden keine Konten, Kennungen oder Nutzungsdaten erhoben; Einstellungen liegen nur lokal auf der Uhr.

## Hinweise

- Die Off-Peak-Regeln, Preise und Feiertagstermine sind Angaben der Anbieter bzw. des chinesischen Staatsrats (Stand Dezember 2026) und können sich ändern – maßgeblich sind die offiziellen Quellen:
  - DeepSeek: <https://api-docs.deepseek.com/quick_start/pricing>
  - MiniMax: offizielle Off-Peak-/Quota-Hinweise (M4, M3.1 Flash, M3)
- Kein Anspruch auf Vollständigkeit oder Aktualität; Nutzung auf eigene Verantwortung.

## Lizenz

[MIT](LICENSE) © 2026 Off-Peak Tracker contributors
