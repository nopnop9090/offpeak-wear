package io.github.nopnop9090.offpeakwear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class OffPeakTest {

    private fun utc(s: String): Instant = Instant.parse(s)

    private fun runsText(flags: BooleanArray): String {
        val runs = mutableListOf<Pair<Int, Int>>()
        var i = 0
        while (i < 24) {
            if (!flags[i]) {
                i++
                continue
            }
            var j = i
            while (j < 24 && flags[j]) j++
            runs.add(i to j)
            i = j
        }
        if (flags[0] && flags[23] && runs.size > 1) {
            val first = runs.removeAt(0)
            val last = runs.removeAt(runs.size - 1)
            runs.add(last.first to first.second + 24)
        }
        return runs.joinToString(" & ") { "${pad2(it.first % 24)}:00–${pad2(it.second % 24)}:00" }
    }

    @Test
    fun deepseekPeakWindowsAreCorrect() {
        assertTrue(deepseekPeak(utc("2026-12-21T01:00:00Z")))
        assertTrue(deepseekPeak(utc("2026-12-21T03:59:59Z")))
        assertFalse(deepseekPeak(utc("2026-12-21T04:00:00Z")))
        assertFalse(deepseekPeak(utc("2026-12-21T05:59:59Z")))
        assertTrue(deepseekPeak(utc("2026-12-21T06:00:00Z")))
        assertTrue(deepseekPeak(utc("2026-12-21T09:59:59Z")))
        assertFalse(deepseekPeak(utc("2026-12-21T10:00:00Z")))
        assertFalse(deepseekPeak(utc("2026-12-21T00:59:59Z")))
        assertFalse(deepseekPeak(utc("2026-12-21T23:00:00Z")))
        // weekend 19./20.12.2026
        assertFalse(deepseekPeak(utc("2026-12-19T02:00:00Z")))
        assertFalse(deepseekPeak(utc("2026-12-20T07:00:00Z")))
        // Friday is still a weekday
        assertTrue(deepseekPeak(utc("2026-12-18T02:00:00Z")))
    }

    @Test
    fun chineseHolidaysSuppressDeepSeekPeak() {
        // 元旦 1.–3.1.2027 (Fri–Sun); Friday would be peak without the holiday rule
        assertTrue(deepseekPeakNoHoliday(utc("2027-01-01T02:00:00Z")))
        assertFalse(deepseekPeak(utc("2027-01-01T02:00:00Z")))
        assertFalse(deepseekPeak(utc("2027-01-03T02:00:00Z")))
        // Mon 4.1.2027 is a normal weekday again
        assertTrue(deepseekPeak(utc("2027-01-04T02:00:00Z")))
        // New Year's Eve 31.12.2026 is not a holiday
        assertTrue(deepseekPeak(utc("2026-12-31T02:00:00Z")))

        // 春节 5.–13.2.2027: Mon 8.2. is covered, Mon 15.2. is not
        assertFalse(deepseekPeak(utc("2027-02-08T02:00:00Z")))
        assertTrue(deepseekPeak(utc("2027-02-15T02:00:00Z")))

        // 国庆节 1.–7.10.2026: Thu 1.10. covered, Thu 8.10. not
        assertFalse(deepseekPeak(utc("2026-10-01T02:00:00Z")))
        assertTrue(deepseekPeak(utc("2026-10-08T02:00:00Z")))
    }

    @Test
    fun holidayBoundaryFollowsBeijingDate() {
        // 31.12.2026 17:00 UTC = 1.1.2027 01:00 Beijing -> holiday
        assertEquals("2027-01-01", beijingDate(utc("2026-12-31T17:00:00Z")).toString())
        assertEquals("元旦", holidayAt(utc("2026-12-31T17:00:00Z"))?.cn)
        // 31.12.2026 15:59 UTC = 31.12.2026 23:59 Beijing -> no holiday yet
        assertEquals("2026-12-31", beijingDate(utc("2026-12-31T15:59:00Z")).toString())
        assertEquals(null, holidayAt(utc("2026-12-31T15:59:00Z")))
    }

    @Test
    fun minimaxOffPeakWindow() {
        assertTrue(minimaxOffPeak(utc("2026-12-21T15:00:00Z")))
        assertTrue(minimaxOffPeak(utc("2026-12-21T23:59:59Z")))
        assertTrue(minimaxOffPeak(utc("2026-12-21T00:30:00Z")))
        assertFalse(minimaxOffPeak(utc("2026-12-21T01:00:00Z")))
        assertFalse(minimaxOffPeak(utc("2026-12-21T14:59:59Z")))
        // No weekday or holiday rules
        assertTrue(minimaxOffPeak(utc("2026-12-19T16:00:00Z")))
        assertTrue(minimaxOffPeak(utc("2027-01-01T16:00:00Z")))
    }

    @Test
    fun typicalPatternInUtc() {
        val p = typicalPattern(utc("2026-12-21T12:00:00Z"), TzView.UTC)
        assertEquals("01:00–04:00 & 06:00–10:00", runsText(p.dsPeak))
        assertEquals("15:00–01:00", runsText(p.mmOff))
    }

    @Test
    fun typicalPatternInBeijing() {
        val p = typicalPattern(utc("2026-12-21T12:00:00Z"), TzView.BEIJING)
        assertEquals("09:00–12:00 & 14:00–18:00", runsText(p.dsPeak))
        assertEquals("23:00–09:00", runsText(p.mmOff))
    }

    @Test
    fun typicalPatternInPst() {
        val p = typicalPattern(utc("2026-12-21T12:00:00Z"), TzView.PST)
        assertEquals("17:00–20:00 & 22:00–02:00", runsText(p.dsPeak))
        assertEquals("07:00–17:00", runsText(p.mmOff))
    }

    @Test
    fun typicalPatternSkipsHolidayForReferenceWeekday() {
        // Holiday Friday 1.1.2027 -> reference is the next normal UTC weekday (Mon 4.1.2027)
        val p = typicalPattern(utc("2027-01-01T02:00:00Z"), TzView.UTC)
        assertEquals("01:00–04:00 & 06:00–10:00", runsText(p.dsPeak))
        // Sunday 20.12.2026 -> reference is Monday 21.12.2026
        val p2 = typicalPattern(utc("2026-12-20T12:00:00Z"), TzView.UTC)
        assertEquals("01:00–04:00 & 06:00–10:00", runsText(p2.dsPeak))
    }

    @Test
    fun nextSwitchFindsBoundaries() {
        val inPeak = nextSwitch(utc("2026-12-21T02:15:00Z"), ::deepseekPeak)!!
        assertEquals(utc("2026-12-21T04:00:00Z"), inPeak.at)
        assertTrue(inPeak.from)
        assertFalse(inPeak.to)

        val offBeforePeak = nextSwitch(utc("2026-12-21T04:30:00Z"), ::deepseekPeak)!!
        assertEquals(utc("2026-12-21T06:00:00Z"), offBeforePeak.at)
        assertFalse(offBeforePeak.from)
        assertTrue(offBeforePeak.to)

        // Exactly on a boundary: the next switch is the following one
        val onBoundary = nextSwitch(utc("2026-12-21T04:00:00Z"), ::deepseekPeak)!!
        assertEquals(utc("2026-12-21T06:00:00Z"), onBoundary.at)

        // Friday after the last peak window -> next peak is Monday 01:00 UTC
        val overWeekend = nextSwitch(utc("2026-12-18T11:00:00Z"), ::deepseekPeak)!!
        assertEquals(utc("2026-12-21T01:00:00Z"), overWeekend.at)

        // Thursday before a holiday Friday -> next peak is Monday 04.01.2027 01:00 UTC
        val overHoliday = nextSwitch(utc("2026-12-31T11:00:00Z"), ::deepseekPeak)!!
        assertEquals(utc("2027-01-04T01:00:00Z"), overHoliday.at)

        // MiniMax: standard at 04:30 UTC -> off-peak begins 15:00 UTC
        val mm = nextSwitch(utc("2026-12-21T04:30:00Z"), ::minimaxStandard)!!
        assertEquals(utc("2026-12-21T15:00:00Z"), mm.at)
        assertTrue(mm.from)
        assertFalse(mm.to)

        // MiniMax: off-peak at 20:00 UTC -> standard begins 01:00 UTC next day
        val mm2 = nextSwitch(utc("2026-12-21T20:00:00Z"), ::minimaxStandard)!!
        assertEquals(utc("2026-12-22T01:00:00Z"), mm2.at)
    }

    @Test
    fun formattingHelpers() {
        assertEquals("00:00:00", fmtCountdown(0))
        assertEquals("01:02:03", fmtCountdown(3723))
        assertEquals("2d 03:04:05", fmtCountdown(2 * 86400 + 3 * 3600 + 4 * 60 + 5))
        assertEquals("00:00:00", fmtCountdown(-5))

        val t = utc("2027-01-04T01:00:00Z") // Monday
        assertEquals("Mo 01:00 UTC", fmtViewEvent(t, TzView.UTC))
        assertEquals("Mo 09:00 UTC+8", fmtViewEvent(t, TzView.BEIJING))
        assertEquals("So 17:00 PST", fmtViewEvent(t, TzView.PST))

        val newYear = CN_HOLIDAYS.first { it.from.toString() == "2027-01-01" }
        assertEquals("1.–3. Jan 2027", fmtHolidayRange(newYear))
        assertEquals("in 12 Tagen", holidayRelativeLabel(newYear, java.time.LocalDate.of(2026, 12, 20)))
        assertEquals("läuft gerade", holidayRelativeLabel(newYear, java.time.LocalDate.of(2027, 1, 2)))
        assertEquals("morgen", holidayRelativeLabel(newYear, java.time.LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun versionComparison() {
        assertTrue(isNewerVersion("1.0.0", "0.9.0"))
        assertTrue(isNewerVersion("1.1.0", "1.0.0"))
        assertTrue(isNewerVersion("1.0.0", "0.9.0-test"))
        assertFalse(isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(isNewerVersion("1.0.0", "1.0.0-test"))
        assertFalse(isNewerVersion("0.9.0", "1.0.0"))
        assertEquals("1.2.3", normalizeVersion("v1.2.3"))
        assertEquals(listOf(1, 2, 3), versionParts("v1.2.3-rc1"))
    }
}
