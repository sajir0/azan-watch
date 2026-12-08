package ir.azan.watch

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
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
        val n = nextAzan(p.city, ZonedDateTime.now())
        setAt(ctx, n.time.toInstant().toEpochMilli(), n.prayer)
    }
}

class AzanReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val p = i.getIntExtra("p", 0)
        val t = i.getLongExtra("t", System.currentTimeMillis())
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("azan", "اذان", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
            }
        )
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, AlertActivity::class.java).putExtra("p", p).putExtra("t", t)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            1,
            NotificationCompat.Builder(ctx, "azan")
                .setSmallIcon(R.drawable.ic_qibla_arrow)
                .setContentTitle("وقت اذان ${Prayer.values()[p].fa}")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setFullScreenIntent(open, true)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
        Alarms.schedule(ctx) // chain the next one
        // refresh watch-face complications now instead of waiting for the 5-minute poll
        ComplicationDataSourceUpdateRequester
            .create(ctx, ComponentName(ctx, AzanComplicationService::class.java)).requestUpdateAll()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) = Alarms.schedule(ctx)
}
