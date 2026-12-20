package io.github.nopnop9090.offpeakwear

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Time logic for the DeepSeek Flash and MiniMax LLM off-peak windows.
 *
 * DeepSeek Flash: peak only Mon–Fri 01:00–04:00 and 06:00–10:00 UTC, except on Chinese public
 * holidays (judged by the Beijing date). Everything else is off-peak (50 % cheaper).
 *
 * MiniMax LLM: off-peak every day 15:00–01:00 UTC (0.5x subscription quota), no weekday or
 * holiday rules.
 */

data class Holiday(val cn: String, val en: String, val from: LocalDate, val to: LocalDate)

/** Chinese public holidays (State Council), Beijing dates. */
val CN_HOLIDAYS: List<Holiday> = listOf(
    Holiday("元旦", "New Year", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3)),
    Holiday("春节", "Spring Festival", LocalDate.of(2026, 2, 15), LocalDate.of(2026, 2, 23)),
    Holiday("清明节", "Qingming", LocalDate.of(2026, 4, 4), LocalDate.of(2026, 4, 6)),
    Holiday("劳动节", "Labor Day", LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5)),
    Holiday("端午节", "Dragon Boat", LocalDate.of(2026, 6, 19), LocalDate.of(2026, 6, 21)),
    Holiday("中秋节", "Mid-Autumn", LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27)),
    Holiday("国庆节", "National Day", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 7)),
    Holiday("元旦", "New Year", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 3)),
    Holiday("春节", "Spring Festival", LocalDate.of(2027, 2, 5), LocalDate.of(2027, 2, 13)),
    Holiday("清明节", "Qingming", LocalDate.of(2027, 4, 3), LocalDate.of(2027, 4, 5)),
    Holiday("劳动节", "Labor Day", LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 5)),
    Holiday("端午节", "Dragon Boat", LocalDate.of(2027, 6, 9), LocalDate.of(2027, 6, 9)),
    Holiday("中秋节", "Mid-Autumn", LocalDate.of(2027, 9, 15), LocalDate.of(2027, 9, 15)),
    Holiday("国庆节", "National Day", LocalDate.of(2027, 10, 1), LocalDate.of(2027, 10, 7))
)

private val HOLIDAY_BY_DATE: Map<LocalDate, Holiday> = buildMap {
    for (h in CN_HOLIDAYS) {
        var d = h.from
        while (!d.isAfter(h.to)) {
            put(d, h)
            d = d.plusDays(1)
        }
    }
}

private val BEIJING_OFFSET: ZoneOffset = ZoneOffset.ofHours(8)

/** Beijing calendar date of an instant. */
fun beijingDate(t: Instant): LocalDate = t.atOffset(BEIJING_OFFSET).toLocalDate()

/** Holiday covering a Beijing calendar date, if any. */
fun holidayOn(date: LocalDate): Holiday? = HOLIDAY_BY_DATE[date]

/** Holiday covering the Beijing date of an instant, if any. */
fun holidayAt(t: Instant): Holiday? = holidayOn(beijingDate(t))

// ---------------------------------------------------------------------------
// State functions. "true" always means the expensive state:
//   DeepSeek -> peak, MiniMax -> standard (not off-peak).
// ---------------------------------------------------------------------------

/** DeepSeek peak without the holiday rule (Mon–Fri 01:00–04:00 and 06:00–10:00 UTC). */
fun deepseekPeakNoHoliday(t: Instant): Boolean {
    val utc = t.atOffset(ZoneOffset.UTC)
    val dow = utc.dayOfWeek
    if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) return false
    val h = utc.hour
    return (h in 1..3) || (h in 6..9)
}

/** DeepSeek Flash peak: weekday window, unless the Beijing date is a Chinese public holiday. */
fun deepseekPeak(t: Instant): Boolean = holidayAt(t) == null && deepseekPeakNoHoliday(t)

/** MiniMax LLM off-peak: daily 15:00–01:00 UTC. */
fun minimaxOffPeak(t: Instant): Boolean {
    val h = t.atOffset(ZoneOffset.UTC).hour
    return h >= 15 || h < 1
}

/** MiniMax LLM "expensive" state (standard quota), the complement of [minimaxOffPeak]. */
fun minimaxStandard(t: Instant): Boolean = !minimaxOffPeak(t)

private const val HOUR_MS = 3_600_000L
private const val DAY_SECONDS = 86_400L

data class Switch(val at: Instant, val from: Boolean, val to: Boolean)

/**
 * Next hour boundary at which [fn] changes its value, searching up to 14 days ahead.
 * All window boundaries are on the full hour, so stepping by hours is exact.
 */
fun nextSwitch(now: Instant, fn: (Instant) -> Boolean): Switch? {
    val cur = fn(now)
    var t = ((now.toEpochMilli() + 1 + HOUR_MS - 1) / HOUR_MS) * HOUR_MS
    for (i in 0 until 24 * 14) {
        val ti = Instant.ofEpochMilli(t)
        val v = fn(ti)
        if (v != cur) return Switch(ti, cur, v)
        t += HOUR_MS
    }
    return null
}

// ---------------------------------------------------------------------------
// Typical-day patterns (24 booleans in the selected view timezone)
// ---------------------------------------------------------------------------

data class Pattern(
    /** DeepSeek: true = peak hour on a normal weekday (no holiday). */
    val dsPeak: BooleanArray,
    /** MiniMax: true = off-peak hour. */
    val mmOff: BooleanArray
)

// ---------------------------------------------------------------------------
// View timezones
// ---------------------------------------------------------------------------

enum class TzView(val label: String) {
    LOCAL("Lokal"),
    PST("PST"),
    BEIJING("Beijing"),
    UTC("UTC");

    fun zone(): ZoneId = when (this) {
        LOCAL -> ZoneId.systemDefault()
        PST -> ZoneOffset.ofHours(-8)
        BEIJING -> ZoneOffset.ofHours(8)
        UTC -> ZoneOffset.UTC
    }

    /** Short zone label, e.g. "UTC", "UTC+8", "PST", "MEZ"/"MESZ" for local time. */
    fun shortLabel(now: Instant): String = when (this) {
        LOCAL -> localZoneName(now)
        PST -> "PST"
        BEIJING -> "UTC+8"
        UTC -> "UTC"
    }

    fun longLabel(now: Instant): String = when (this) {
        LOCAL -> "Lokal (${localZoneName(now)})"
        PST -> "PST (UTC−8)"
        BEIJING -> "Beijing (UTC+8)"
        UTC -> "UTC"
    }
}

private val ZONE_SHORT_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("zzz", Locale.GERMANY)

/** Short abbreviation of the device timezone, e.g. "MEZ" / "MESZ". */
fun localZoneName(now: Instant): String = try {
    ZONE_SHORT_FORMAT.format(now.atZone(ZoneId.systemDefault()))
} catch (e: Exception) {
    ZoneId.systemDefault().id
}

private val WEEKDAYS = arrayOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa")
private val MONTHS = arrayOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez")

/** Weekday short name for a date ("Mo", "Di", …). */
fun weekdayShort(date: LocalDate): String = WEEKDAYS[date.dayOfWeek.value % 7]

/** UTC instant for a wall-clock hour (hh:00) on a local date in the given zone. */
fun zonedHourInstant(date: LocalDate, hour: Int, zone: ZoneId): Instant =
    date.atTime(hour, 0).atZone(zone).toInstant()

/** Next UTC weekday (Mon–Fri) that is not a Chinese holiday, at 12:00 UTC. */
fun normalWeekdayRefUTC(now: Instant): Instant {
    val utc = now.atOffset(ZoneOffset.UTC)
    val base = utc.toLocalDate().atTime(12, 0).toInstant(ZoneOffset.UTC)
    for (i in 0 until 40) {
        val t = base.plusSeconds(i * DAY_SECONDS)
        val dow = t.atOffset(ZoneOffset.UTC).dayOfWeek
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) continue
        if (holidayAt(t) != null) continue
        return t
    }
    return base
}

/**
 * 24-hour profile in the selected view timezone: DeepSeek on a normal weekday (reference day is
 * the next non-holiday UTC weekday), MiniMax on today's date. Mirrors the website logic.
 */
fun typicalPattern(now: Instant, view: TzView): Pattern {
    val zone = view.zone()
    val today = now.atZone(zone).toLocalDate()
    val refDate = normalWeekdayRefUTC(now).atZone(zone).toLocalDate()
    val ds = BooleanArray(24) { h ->
        deepseekPeakNoHoliday(zonedHourInstant(refDate, h, zone).plusSeconds(1800))
    }
    val mm = BooleanArray(24) { h ->
        minimaxOffPeak(zonedHourInstant(today, h, zone).plusSeconds(1800))
    }
    return Pattern(dsPeak = ds, mmOff = mm)
}

// ---------------------------------------------------------------------------
// Formatting
// ---------------------------------------------------------------------------

fun pad2(n: Int): String = n.toString().padStart(2, '0')
fun pad2(n: Long): String = n.toString().padStart(2, '0')

/** Countdown as "HH:MM:SS", prefixed with "Xd " when at least one day remains. */
fun fmtCountdown(totalSeconds: Long): String {
    val sec = totalSeconds.coerceAtLeast(0)
    val d = sec / 86400
    val h = (sec % 86400) / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    val sb = StringBuilder()
    if (d > 0) sb.append(d).append("d ")
    sb.append(pad2(h)).append(':').append(pad2(m)).append(':').append(pad2(s))
    return sb.toString()
}

/** Event timestamp in the view timezone, e.g. "Mo 09:00 UTC" or "So 17:00 PST". */
fun fmtViewEvent(t: Instant, view: TzView): String {
    val z = t.atZone(view.zone())
    return "${WEEKDAYS[z.dayOfWeek.value % 7]} ${pad2(z.hour)}:${pad2(z.minute)} ${view.shortLabel(t)}"
}

/** Holiday date range, e.g. "1.–3. Jan 2027" or "25. Sep – 7. Okt 2026". */
fun fmtHolidayRange(h: Holiday): String {
    val f = h.from
    val t = h.to
    return if (f.year == t.year && f.monthValue == t.monthValue) {
        if (f.dayOfMonth == t.dayOfMonth) {
            "${f.dayOfMonth}. ${MONTHS[f.monthValue - 1]} ${f.year}"
        } else {
            "${f.dayOfMonth}.–${t.dayOfMonth}. ${MONTHS[f.monthValue - 1]} ${f.year}"
        }
    } else {
        "${f.dayOfMonth}. ${MONTHS[f.monthValue - 1]} – ${t.dayOfMonth}. ${MONTHS[t.monthValue - 1]} ${t.year}"
    }
}

/** Relative German label for a holiday: "läuft gerade", "morgen" or "in N Tagen". */
fun holidayRelativeLabel(h: Holiday, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, h.from)
    return when {
        !today.isBefore(h.from) && !today.isAfter(h.to) -> "läuft gerade"
        days == 1L -> "morgen"
        else -> "in $days Tagen"
    }
}
