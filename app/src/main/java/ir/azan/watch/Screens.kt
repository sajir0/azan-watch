package ir.azan.watch

import android.app.NotificationManager
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.material.Text
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Qibla
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import kotlin.math.abs

@Composable
fun Home(onQibla: () -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val now by produceState(ZonedDateTime.now()) {
        while (true) { value = ZonedDateTime.now(); delay(10_000) }
    }
    Live.version // re-read prefs after Settings changes
    val city = Prefs(ctx).city
    val today = prayerTimes(city, now.toLocalDate())
    val next = nextAzan(city, now)
    val night = now.isBefore(today.getValue(Prayer.SUNRISE)) || !now.isBefore(today.getValue(Prayer.MAGHRIB))

    Screen(if (night) R.drawable.bg_home_night else R.drawable.bg_home_day) {
      // swipe up -> settings, swipe right-to-left -> qibla (left-to-right stays the system "back" swipe)
      Box(Modifier.at(0f, 0f, 450f, 450f).pointerInput(Unit) {
        var dx = 0f
        var dy = 0f
        detectDragGestures(
            onDragStart = { dx = 0f; dy = 0f },
            onDrag = { _, d -> dx += d.x; dy += d.y },
            onDragEnd = {
                val min = size.width * 0.15f
                if (abs(dy) > abs(dx) && dy < -min) onSettings()
                else if (abs(dx) > abs(dy) && dx < -min) onQibla()
            },
        )
      }) {
        Box(Modifier.at(105f, 26f, 240f, 136f), Alignment.Center) {
            // Vazirmatn's default line box is tall; fixed line heights keep title, time and pill tight together
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((2 * k).dp),
            ) {
                // Text(lineHeight=) did not shrink Vazirmatn's line box on the watch, so fix the heights explicitly
                Text("اذان ${next.prayer.fa} به افق ${city.name}", color = Color.White, fontSize = (19 * k).sp,
                    fontWeight = FontWeight.Bold, fontFamily = Vazir, maxLines = 1,
                    modifier = Modifier.padding(horizontal = (16 * k).dp)
                        .height((24 * k).dp).wrapContentHeight(Alignment.CenterVertically, unbounded = true))
                Text(next.time.hhmm(), color = Color.White, fontSize = (56 * k).sp,
                    fontWeight = FontWeight.ExtraBold, fontFamily = Vazir,
                    modifier = Modifier.height((60 * k).dp).wrapContentHeight(Alignment.CenterVertically, unbounded = true))
                Box(
                    Modifier.height((32 * k).dp).clip(RoundedCornerShape((16 * k).dp)).background(Gold)
                        .padding(horizontal = (20 * k).dp),
                    Alignment.Center,
                ) {
                    Text(remaining(now, next.time), color = Navy, fontSize = (17 * k).sp,
                        fontWeight = FontWeight.Bold, fontFamily = Vazir, maxLines = 1)
                }
            }
        }

        // other five times in day order; row 1 right-to-left, then row 2 right-to-left
        val slots = listOf(
            floatArrayOf(289f, 168f, 116f), floatArrayOf(167f, 168f, 116f), floatArrayOf(45f, 168f, 116f),
            floatArrayOf(228f, 230f, 124f), floatArrayOf(98f, 230f, 124f),
        )
        Prayer.values().filter { it != next.prayer }.zip(slots).forEach { (p, s) ->
            val t = today.getValue(p)
            val c = if (night && t.isBefore(now)) PassedNight else Color.White
            Box(Modifier.at(s[0], s[1], s[2], 56f), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.fa, color = c, fontSize = (14 * k).sp, fontWeight = FontWeight.Bold, fontFamily = Vazir)
                    Text(t.hhmm(), color = c, fontSize = (23 * k).sp, fontWeight = FontWeight.ExtraBold, fontFamily = Vazir)
                }
            }
        }
      }
    }
}

@Composable
fun QiblaScreen() {
    val ctx = LocalContext.current
    val bearing = remember { Qibla(Coordinates(Prefs(ctx).city.lat, Prefs(ctx).city.lon)).direction.toFloat() }
    // sensor azimuth is relative to magnetic north, the qibla bearing to true north
    val declination = remember {
        val c = Prefs(ctx).city
        GeomagneticField(c.lat.toFloat(), c.lon.toFloat(), 0f, System.currentTimeMillis()).declination
    }
    var heading by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(SensorManager::class.java)
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val l = object : SensorEventListener {
            val r = FloatArray(9)
            val o = FloatArray(3)
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(r, e.values)
                SensorManager.getOrientation(r, o)
                heading = Math.toDegrees(o[0].toDouble()).toFloat() + declination
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor == null) hasSensor = false else sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }

    val turn = bearing - heading
    val aligned = hasSensor && abs(((turn + 540f) % 360f) - 180f) < 8f

    Screen(R.drawable.bg_qibla) {
        Image(painterResource(R.drawable.qibla_ring), null, Modifier.at(0f, 0f, 450f, 450f))
        Image(painterResource(R.drawable.ic_qibla_arrow), null, Modifier.at(169f, 96f, 112f, 192f).rotate(turn))
        Label("قبله", 0f, 28f, 450f, 34f, 24f)
        Label(
            if (!hasSensor) "قطب‌نما ندارد" else if (aligned) "رو به قبله" else "بچرخید",
            0f, 332f, 450f, 40f, 28f, color = if (aligned) Gold else Color.White,
        )
        Label("ساعت را صاف نگه دارید", 0f, 374f, 450f, 26f, 17f, FontWeight.Normal, Color(0xFFD5DCEA))
    }
}

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    Live.version // recompose when a GPS fix arrives
    var cityIdx by remember { mutableStateOf(prefs.cityIdx) }
    var alerts by remember { mutableStateOf(prefs.alerts) }

    var auto by remember { mutableStateOf(prefs.auto) }

    val rows = listOf<Triple<String, String, () -> Unit>>(
        // cycle: خودکار (GPS) -> each fixed city -> back to خودکار
        Triple("موقعیت", when {
            !auto -> CITIES[cityIdx].name
            prefs.fix == null -> "خودکار (${CITIES[cityIdx].name})" // no GPS fix yet: the fallback city is in use
            else -> "خودکار"
        }) {
            if (auto) { auto = false; cityIdx = 0 }
            else if (cityIdx + 1 == CITIES.size) { auto = true; cityIdx = 0; refreshLocation(ctx) } // fallback city = Tehran, not the last one cycled
            else cityIdx++
            prefs.auto = auto; prefs.cityIdx = cityIdx; Live.version++; Alarms.schedule(ctx)
        },
        Triple("اذان", when {
            !alerts -> "خاموش"
            !ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled() -> "بدون اجازه"
            else -> "روشن"
        }) {
            alerts = !alerts
            prefs.alerts = alerts; Alarms.schedule(ctx)
        },
        Triple("آزمایش", "اجرا") {
            // plays the real azan service, and opens the alert screen right away (a real alarm only gets a
            // full-screen alert when the watch screen is off; with the screen on it shows a notification)
            val now = System.currentTimeMillis()
            Alarms.ring(ctx, Prayer.DHUHR, now)
            ctx.startActivity(
                Intent(ctx, AlertActivity::class.java).putExtra("p", Prayer.DHUHR.ordinal).putExtra("t", now)
            )
        },
    )

    Screen(R.drawable.bg_settings) {
        ScalingLazyColumn(
            Modifier.at(0f, 0f, 450f, 450f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = (70 * k).dp, bottom = (40 * k).dp),
            verticalArrangement = Arrangement.spacedBy((10 * k).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(rows) { i, (label, value, onClick) ->
                val w = if (i == 0 || i == rows.lastIndex) 340f else 380f
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { // label on the right
                    Row(
                        Modifier.width((w * k).dp).height((70 * k).dp)
                            .clip(RoundedCornerShape((35 * k).dp))
                            .background(Color(0xFF96AFF0).copy(alpha = 0.22f))
                            .clickable(onClick = onClick)
                            .padding(horizontal = (28 * k).dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = Color.White, fontSize = (20 * k).sp, fontFamily = Vazir)
                        Text(value, color = Gold, fontSize = (20 * k).sp, fontFamily = Vazir)
                    }
                }
            }
        }
        Label("تنظیمات", 0f, 30f, 450f, 34f, 24f)
    }
}
