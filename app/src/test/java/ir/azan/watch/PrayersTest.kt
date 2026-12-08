package ir.azan.watch

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

class PrayersTest {
    private val zone = ZoneId.of("Asia/Tehran")
    private val tehran = CITIES[0]
    private fun at(h: Int, m: Int = 0, day: Int = 8) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone)

    @Before fun useTehranZone() = TimeZone.setDefault(TimeZone.getTimeZone(zone))

    @Test fun afterMaghribNextIsTomorrowsFajr() {
        val n = nextAzan(tehran, at(23))
        assertEquals(Prayer.FAJR, n.prayer)
        assertEquals(LocalDate.of(2026, 12, 9), n.time.toLocalDate())
    }

    @Test fun midnightIsNeverTheNextAzan() = assertEquals(Prayer.FAJR, nextAzan(tehran, at(20)).prayer)

    @Test fun shariaMidnightIsBetweenSunsetAndTomorrowsFajr() {
        val t = prayerTimes(tehran, LocalDate.of(2026, 12, 8))
        val mid = t.getValue(Prayer.MIDNIGHT)
        val tomorrowFajr = prayerTimes(tehran, LocalDate.of(2026, 12, 9)).getValue(Prayer.FAJR)
        val sunset = t.getValue(Prayer.MAGHRIB).minusMinutes(17)
        // exactly halfway (to the minute) and in the evening
        val gap = java.time.Duration.between(sunset, mid).toMinutes() - java.time.Duration.between(mid, tomorrowFajr).toMinutes()
        assertEquals(true, kotlin.math.abs(gap) <= 1)
        assertEquals(true, mid.hour in 22..23)
    }

    @Test fun afternoonNextIsAsr() = assertEquals(Prayer.ASR, nextAzan(tehran, at(13)).prayer)

    @Test fun asrIsShownButNeverRings() = assertEquals(Prayer.MAGHRIB, nextAzan(tehran, at(13), ringOnly = true).prayer)

    @Test fun sunriseIsNeverTheNextAzan() = assertEquals(Prayer.DHUHR, nextAzan(tehran, at(6, 30)).prayer)

    @Test fun persianDigits() = assertEquals("۱۲:۳۰", "12:30".fa())

    @Test fun remainingRoundsUpToTheMinute() {
        val from = at(10)
        assertEquals("‏۱ ساعت و ۱ دقیقه", remaining(from, from.plusSeconds(3601)))
        assertEquals("‏۵ دقیقه", remaining(from, from.plusMinutes(5)))
    }
}
