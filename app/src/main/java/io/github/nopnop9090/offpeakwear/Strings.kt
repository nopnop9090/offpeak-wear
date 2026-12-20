package io.github.nopnop9090.offpeakwear

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** UI language after resolving the user setting against the system language. */
enum class Lang { DE, EN }

/** Persisted language setting: automatic (system language), German or English. */
enum class AppLang(val id: String) {
    SYSTEM("system"),
    DE("de"),
    EN("en");

    companion object {
        fun fromId(id: String?): AppLang = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/** SYSTEM follows the device language: German if it starts with "de", English for everything else. */
fun resolveLang(setting: AppLang, deviceLanguage: String): Lang = when (setting) {
    AppLang.DE -> Lang.DE
    AppLang.EN -> Lang.EN
    AppLang.SYSTEM -> if (deviceLanguage.lowercase(Locale.ROOT).startsWith("de")) Lang.DE else Lang.EN
}

private val ZONE_FMT_DE: DateTimeFormatter = DateTimeFormatter.ofPattern("zzz", Locale.GERMANY)
private val ZONE_FMT_EN: DateTimeFormatter = DateTimeFormatter.ofPattern("zzz", Locale.ENGLISH)

/** All localized UI and formatting strings for one language. */
class Strings(val lang: Lang) {
    val isEn: Boolean = lang == Lang.EN

    // --- pages / status ---
    val title = "OFF-PEAK TRACKER"
    val deepseekTitle = "DEEPSEEK FLASH"
    val minimaxTitle = "MINIMAX LLM"
    val tPeak = "PEAK"
    val tOffPeak = "OFF-PEAK"
    val tStandard = "STANDARD"
    val holidayWord: String get() = if (isEn) "HOLIDAY" else "FEIERTAG"

    private val weekdays: Array<String>
        get() = if (isEn) arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        else arrayOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa")

    private val months: Array<String>
        get() = if (isEn) arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        else arrayOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez")

    fun weekdayShort(date: LocalDate): String = weekdays[date.dayOfWeek.value % 7]

    // --- time zones ---
    fun tzLabel(view: TzView): String = when (view) {
        TzView.LOCAL -> if (isEn) "Local" else "Lokal"
        TzView.PST -> "PST"
        TzView.BEIJING -> "Beijing"
        TzView.UTC -> "UTC"
    }

    fun localZoneName(now: Instant): String = try {
        (if (isEn) ZONE_FMT_EN else ZONE_FMT_DE).format(now.atZone(ZoneId.systemDefault()))
    } catch (e: Exception) {
        ZoneId.systemDefault().id
    }

    fun tzShortLabel(view: TzView, now: Instant): String = when (view) {
        TzView.LOCAL -> localZoneName(now)
        TzView.PST -> "PST"
        TzView.BEIJING -> "UTC+8"
        TzView.UTC -> "UTC"
    }

    // --- next switch ---
    fun fmtEvent(t: Instant, view: TzView): String {
        val z = t.atZone(view.zone())
        return "${weekdays[z.dayOfWeek.value % 7]} ${pad2(z.hour)}:${pad2(z.minute)} ${tzShortLabel(view, t)}"
    }

    fun fmtNextSwitch(target: String, at: Instant, view: TzView): String {
        val whenText = fmtEvent(at, view)
        return if (isEn) "→ $target from $whenText" else "→ $target ab $whenText"
    }

    // --- holidays ---
    fun holidayName(h: Holiday): String = if (isEn) h.en else h.cn

    /** Page title on a holiday: Chinese name + localized "holiday" word (fits the watch header). */
    fun holidayPageTitle(h: Holiday): String = "${h.cn} · $holidayWord"

    fun fmtHolidayRange(h: Holiday): String {
        val f = h.from
        val t = h.to
        return if (isEn) {
            val mf = months[f.monthValue - 1]
            val mt = months[t.monthValue - 1]
            when {
                f == t -> "$mf ${f.dayOfMonth}, ${f.year}"
                f.year == t.year && f.monthValue == t.monthValue -> "$mf ${f.dayOfMonth}–${t.dayOfMonth}, ${f.year}"
                else -> "$mf ${f.dayOfMonth} – $mt ${t.dayOfMonth}, ${t.year}"
            }
        } else {
            if (f.year == t.year && f.monthValue == t.monthValue) {
                if (f.dayOfMonth == t.dayOfMonth) "${f.dayOfMonth}. ${months[f.monthValue - 1]} ${f.year}"
                else "${f.dayOfMonth}.–${t.dayOfMonth}. ${months[f.monthValue - 1]} ${f.year}"
            } else {
                "${f.dayOfMonth}. ${months[f.monthValue - 1]} – ${t.dayOfMonth}. ${months[t.monthValue - 1]} ${t.year}"
            }
        }
    }

    fun holidayRelativeLabel(h: Holiday, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, h.from)
        return when {
            !today.isBefore(h.from) && !today.isAfter(h.to) -> if (isEn) "ongoing" else "läuft gerade"
            days == 1L -> if (isEn) "tomorrow" else "morgen"
            else -> if (isEn) "in $days days" else "in $days Tagen"
        }
    }

    // --- settings ---
    val sectionScheme: String get() = if (isEn) "Color scheme" else "Farbschema"
    val sectionLanguage: String get() = if (isEn) "Language" else "Sprache"
    val sectionTimezone: String get() = if (isEn) "Time zone" else "Zeitzone"
    val sectionDisplay: String get() = if (isEn) "Display" else "Anzeige"
    val sectionUpdate: String get() = "Update"
    val sectionHolidays: String get() = if (isEn) "Upcoming holidays (CN)" else "Nächste Feiertage (CN)"
    val noHolidays: String get() = if (isEn) "No holidays in the list from today." else "Keine Feiertage in der Liste ab heute."

    val langAuto: String get() = "Auto"
    val langGerman: String get() = "Deutsch"
    val langEnglish: String get() = "English"
    val keepScreenOn: String get() = if (isEn) "Keep screen on" else "Display an halten"

    val updateViaGithub: String get() = if (isEn) "Update check via GitHub Releases" else "Update-Check über GitHub Releases"
    val checkForUpdate: String get() = if (isEn) "Check for update" else "Nach Update suchen"
    val checkingUpdates: String get() = if (isEn) "Checking for updates …" else "Suche nach Updates …"
    val checkingShort: String get() = if (isEn) "Checking …" else "Prüfe …"
    fun upToDate(current: String): String = if (isEn) "Up to date · v$current" else "Alles aktuell · v$current"
    val checkAgain: String get() = if (isEn) "Check again" else "Erneut prüfen"
    fun fmtSize(bytes: Long): String =
        String.format(if (isEn) Locale.US else Locale.GERMANY, "%.1f MB", bytes / 1048576.0)
    fun updateAvailable(tag: String, size: Long): String =
        (if (isEn) "Update $tag available" else "Update $tag verfügbar") + if (size > 0) " · ${fmtSize(size)}" else ""
    val downloadInstall: String get() = if (isEn) "Download & install" else "Laden & installieren"
    fun downloading(tag: String, progress: Float?): String {
        val pct = progress?.let { " ${(it * 100).toInt()} %" } ?: ""
        return if (isEn) "Downloading $tag …$pct" else "Lade $tag …$pct"
    }
    val downloadingShort: String get() = if (isEn) "Downloading …" else "Lade …"
    fun loaded(tag: String): String = if (isEn) "$tag downloaded" else "$tag geladen"
    val openInstaller: String get() = if (isEn) "Open installer" else "Installer öffnen"
    val needPermission: String
        get() = if (isEn) "Allow unknown sources – then tap again" else "Unbekannte Quellen erlauben – dann erneut tippen"
    val retryInstall: String get() = if (isEn) "Retry install" else "Erneut installieren"
    fun versionLine(version: String, repo: String): String = "Version $version · $repo"

    val footer: String
        get() = if (isEn) {
            "DeepSeek Flash: peak Mon–Fri 01–04 & 06–10 UTC, except Chinese public holidays. " +
                "MiniMax LLM: off-peak daily 15–01 UTC."
        } else {
            "DeepSeek Flash: Peak Mo–Fr 01–04 & 06–10 UTC, nicht an chinesischen Feiertagen. " +
                "MiniMax LLM: Off-Peak täglich 15–01 UTC."
        }

    fun errorText(kind: UpdateErrorKind, arg: String?): String {
        val a = arg ?: "?"
        return when (kind) {
            UpdateErrorKind.NO_RELEASE -> if (isEn) "No release published yet" else "Noch kein Release veröffentlicht"
            UpdateErrorKind.RATE_LIMIT ->
                if (isEn) "GitHub rate limit reached – try again later" else "GitHub-Limit erreicht – später erneut versuchen"
            UpdateErrorKind.HTTP_ERROR -> if (isEn) "GitHub returned error $a" else "GitHub antwortet mit Fehler $a"
            UpdateErrorKind.UNEXPECTED_RESPONSE -> if (isEn) "Unexpected response from GitHub" else "Unerwartete Antwort von GitHub"
            UpdateErrorKind.NO_APK -> if (isEn) "Release contains no APK" else "Release enthält kein APK"
            UpdateErrorKind.NET_DNS -> if (isEn) "No internet connection (DNS)" else "Keine Internetverbindung (DNS)"
            UpdateErrorKind.NET_TIMEOUT -> if (isEn) "Timed out – check connection" else "Zeitüberschreitung – Verbindung prüfen"
            UpdateErrorKind.NET_CONNECT -> if (isEn) "Cannot connect to GitHub" else "Keine Verbindung zu GitHub"
            UpdateErrorKind.NET_OTHER -> if (isEn) "Network error: $a" else "Netzwerkfehler: $a"
            UpdateErrorKind.DOWNLOAD_HTTP -> if (isEn) "Download failed (HTTP $a)" else "Download fehlgeschlagen (HTTP $a)"
            UpdateErrorKind.DOWNLOAD_ABORTED -> {
                val suffix = arg?.let { " ($it)" } ?: ""
                if (isEn) "Download aborted$suffix" else "Download abgebrochen$suffix"
            }
            UpdateErrorKind.INVALID_APK -> if (isEn) "Downloaded file is not a valid APK" else "Download ist keine gültige APK"
            UpdateErrorKind.FILE_MISSING ->
                if (isEn) "Update file missing – please download again" else "Update-Datei fehlt – bitte erneut laden"
            UpdateErrorKind.SETTINGS_MISSING ->
                if (isEn) "Unknown sources not allowed – settings not found" else "Unbekannte Quellen nicht erlaubt – Einstellungen nicht gefunden"
            UpdateErrorKind.SETTINGS_FORBIDDEN -> if (isEn) "Unknown sources not allowed" else "Unbekannte Quellen nicht erlaubt"
            UpdateErrorKind.URI_FAILED -> if (isEn) "Could not share the update file" else "Update-Datei konnte nicht freigegeben werden"
            UpdateErrorKind.NO_INSTALLER -> if (isEn) "No installer found on the watch" else "Kein Installer auf der Uhr gefunden"
            UpdateErrorKind.INSTALL_FORBIDDEN -> if (isEn) "Installation not allowed" else "Installation nicht erlaubt"
            UpdateErrorKind.CHECK_FAILED -> if (isEn) "Update check failed" else "Update-Check fehlgeschlagen"
            UpdateErrorKind.DOWNLOAD_FAILED -> if (isEn) "Download failed" else "Download fehlgeschlagen"
        }
    }
}
