package ir.azan.watch

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class City(val name: String, val lat: Double, val lon: Double)

val CITIES = listOf(
    City("تهران", 35.6892, 51.3890),
    City("مشهد", 36.2605, 59.6168),
    City("اصفهان", 32.6546, 51.6680),
    City("شیراز", 29.5918, 52.5837),
    City("تبریز", 38.0962, 46.2738),
    City("اهواز", 31.3183, 48.6706),
    City("قم", 34.6401, 50.8764),
)

enum class Prayer(val fa: String) {
    FAJR("صبح"), SUNRISE("طلوع"), DHUHR("ظهر"), ASR("عصر"), MAGHRIB("مغرب"), MIDNIGHT("نیمه‌شب");

    /** Counted as "next prayer" on screen: everything except sunrise and the Sharia midnight. */
    val shown get() = this != SUNRISE && this != MIDNIGHT

    /** The azan (sound + alert) only rings for these three. */
    val rings get() = this == FAJR || this == DHUHR || this == MAGHRIB
}

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("azan", Context.MODE_PRIVATE)
    var cityIdx: Int
        get() = sp.getInt("city", 0).coerceIn(CITIES.indices)
        set(v) = sp.edit().putInt("city", v).apply()
    var alerts: Boolean
        get() = sp.getBoolean("alerts", true)
        set(v) = sp.edit().putBoolean("alerts", v).apply()
    /** true = use the last GPS fix (falls back to the chosen city until one exists). */
    var auto: Boolean
        get() = sp.getBoolean("auto", true)
        set(v) = sp.edit().putBoolean("auto", v).apply()
    var fix: City?
        get() = if (sp.contains("lat")) sp.getFloat("lat", 0f).toDouble().let { lat ->
            val lon = sp.getFloat("lon", 0f).toDouble()
            City(cityNear(lat, lon), lat, lon)
        } else null
        set(v) { if (v != null) sp.edit().putFloat("lat", v.lat.toFloat()).putFloat("lon", v.lon.toFloat()).apply() }
    val city get() = (if (auto) fix else null) ?: CITIES[cityIdx]
}

/** Name of the listed city within ~60 km of the fix, else a generic label (the list is short, not a geocoder). */
fun cityNear(lat: Double, lon: Double): String {
    val k = Math.cos(Math.toRadians(lat))
    val c = CITIES.minByOrNull { Math.hypot(it.lat - lat, (it.lon - lon) * k) }!!
    return if (Math.hypot(c.lat - lat, (c.lon - lon) * k) * 111 < 60) c.name else "موقعیت شما"
}

/** Bumped by Settings so Home/Tile-driven screens re-read Prefs. */
object Live {
    var version by mutableIntStateOf(0)
}

// University of Tehran: fajr 17.7. adhan 1.2.1 has no 4.5 deg maghrib angle,
// shortcut: maghrib = sunset + 17 min (within ~2 min of the true angle year-round at Iran's latitudes), upgrade to adhan2 for TEHRAN.
private const val MAGHRIB_DELAY_MIN = 17
private val TEHRAN = CalculationParameters(17.7, 14.0, CalculationMethod.OTHER)
    .also { it.adjustments.maghrib = MAGHRIB_DELAY_MIN }

fun prayerTimes(city: City, d: LocalDate): Map<Prayer, ZonedDateTime> {
    fun at(day: LocalDate) = PrayerTimes(
        Coordinates(city.lat, city.lon), DateComponents(day.year, day.monthValue, day.dayOfMonth), TEHRAN,
    )
    val pt = at(d)
    // Sharia midnight (Jafari): halfway between sunset and tomorrow's fajr
    val sunset = pt.maghrib.time - MAGHRIB_DELAY_MIN * 60_000L
    val midnight = java.util.Date(sunset + (at(d.plusDays(1)).fajr.time - sunset) / 2)
    val z = ZoneId.systemDefault()
    return mapOf(
        Prayer.FAJR to pt.fajr, Prayer.SUNRISE to pt.sunrise, Prayer.DHUHR to pt.dhuhr,
        Prayer.ASR to pt.asr, Prayer.MAGHRIB to pt.maghrib, Prayer.MIDNIGHT to midnight,
    ).mapValues { it.value.toInstant().atZone(z) }
}

data class Next(val prayer: Prayer, val time: ZonedDateTime)

/**
 * Next prayer to show (ringOnly = false) or next azan that actually rings (ringOnly = true).
 * Tomorrow's fajr once maghrib has passed.
 */
fun nextAzan(city: City, now: ZonedDateTime, ringOnly: Boolean = false): Next {
    for (day in 0L..1L) {
        prayerTimes(city, now.toLocalDate().plusDays(day))
            .filter { (if (ringOnly) it.key.rings else it.key.shown) && it.value.isAfter(now) }
            .minByOrNull { it.value }
            ?.let { return Next(it.key, it.value) }
    }
    error("no next prayer") // unreachable: tomorrow's fajr is always after now
}

fun String.fa() = map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

private val HHMM = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
fun ZonedDateTime.hhmm() = format(HHMM).fa()

fun remaining(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = (Duration.between(from, to).seconds + 59) / 60
    val h = m / 60
    // leading RLM so the number stays on the right in right-to-left text
    return "‏" + (if (h > 0) "$h ساعت و ${m % 60} دقیقه" else "$m دقیقه").fa()
}
