package ir.azan.watch

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Foreground service that plays the azan itself (res/raw/azan.*, else the alarm tone) on the alarm stream,
 * so the sound no longer depends on the watch showing a notification. Stops when the clip ends or on "stop".
 */
class AzanService : Service() {
    private var player: MediaPlayer? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        val p = i?.getIntExtra("p", 0) ?: 0
        val t = i?.getLongExtra("t", System.currentTimeMillis()) ?: System.currentTimeMillis()

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("azan3", "اذان", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // the service plays the sound
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
            }
        )
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, AlertActivity::class.java).putExtra("p", p).putExtra("t", t)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, AzanService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE,
        )
        startForeground(
            1,
            NotificationCompat.Builder(this, "azan3")
                .setSmallIcon(R.drawable.ic_qibla_arrow)
                .setContentTitle("وقت اذان ${Prayer.values()[p].fa}")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setFullScreenIntent(open, true)
                .setContentIntent(open)
                .addAction(0, "توقف", stop)
                .build(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )

        player?.release()
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                )
                val raw = resources.getIdentifier("azan", "raw", packageName)
                if (raw != 0) resources.openRawResourceFd(raw).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                else setDataSource(this@AzanService, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                setOnCompletionListener { stopSelf() }
                prepare()
                start()
            }
        }.getOrNull() // no sound is better than a crashed service: the notification and vibration still fire
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        player?.release()
        super.onDestroy()
    }
}
