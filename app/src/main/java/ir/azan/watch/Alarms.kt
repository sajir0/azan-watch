package ir.azan.watch

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import java.time.ZonedDateTime

object Alarms {
    private fun pending(ctx: Context, prayer: Prayer, millis: Long) = PendingIntent.getBroadcast(
        ctx, 1,
        Intent(ctx, AzanReceiver::class.java).putExtra("p", prayer.ordinal).putExtra("t", millis),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun setAt(ctx: Context, millis: Long, prayer: Prayer) {
        // setAlarmClock is exact; on Android 14 it needs USE_EXACT_ALARM (auto-granted at install for alarm-type apps)
        val show = PendingIntent.getActivity(
            ctx, 2, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        ctx.getSystemService(AlarmManager::class.java)
            .setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), pending(ctx, prayer, millis))
    }

    fun schedule(ctx: Context) {
        val p = Prefs(ctx)
        if (!p.alerts) {
            ctx.getSystemService(AlarmManager::class.java).cancel(pending(ctx, Prayer.FAJR, 0))
            return
        }
        val n = nextAzan(p.city, ZonedDateTime.now(), ringOnly = true)
        setAt(ctx, n.time.toInstant().toEpochMilli(), n.prayer)
    }

    /** Plays the azan and shows the alert; same path for the real alarm and the test button. */
    fun ring(ctx: Context, prayer: Prayer, millis: Long) = ContextCompat.startForegroundService(
        ctx, Intent(ctx, AzanService::class.java).putExtra("p", prayer.ordinal).putExtra("t", millis),
    )
}

class AzanReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        Alarms.ring(ctx, Prayer.values()[i.getIntExtra("p", 0)], i.getLongExtra("t", System.currentTimeMillis()))
        Alarms.schedule(ctx) // chain the next one
        // refresh watch-face complications now instead of waiting for the 5-minute poll
        ComplicationDataSourceUpdateRequester
            .create(ctx, ComponentName(ctx, AzanComplicationService::class.java)).requestUpdateAll()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) = Alarms.schedule(ctx)
}
