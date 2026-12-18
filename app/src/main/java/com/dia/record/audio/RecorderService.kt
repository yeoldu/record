package com.dia.record.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.dia.record.MainActivity
import com.dia.record.R
import com.dia.record.RecordApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/**
 * Держит запись живой при выключенном экране: уведомление переднего плана с типом
 * «микрофон» и частичная блокировка сна. Саму запись ведёт [Recorder].
 */
class RecorderService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private val scope = CoroutineScope(Dispatchers.Main)
    private var watcher: Job? = null
    private var holdsHeadset = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { Recorder.stop(); return START_NOT_STICKY }
            ACTION_PAUSE -> { Recorder.pause(); return START_NOT_STICKY }
            ACTION_RESUME -> { Recorder.resume(); return START_NOT_STICKY }
        }
        ensureChannel()
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(false),
            if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
        )
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "record:recording").apply { acquire(6 * 60 * 60 * 1000L) }
        watcher = scope.launch {
            Recorder.state.distinctUntilChangedBy { it.status }.collect {
                HeadsetButtons.updateState()
                if (it.status == RecStatus.RECORDING || it.status == RecStatus.PAUSED) {
                    getSystemService(NotificationManager::class.java)
                        .notify(NOTIFICATION_ID, buildNotification(it.status == RecStatus.PAUSED))
                }
            }
        }
        HeadsetButtons.acquire(this)
        holdsHeadset = true
        Recorder.start(this, RecordApp.settings.value) { scope.launch { stopSelf() } }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        watcher?.cancel()
        if (holdsHeadset) HeadsetButtons.release()
        HeadsetButtons.updateState()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW))
    }

    private fun buildNotification(paused: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(a: String, code: Int) = PendingIntent.getService(
            this, code, Intent(this, RecorderService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(getString(if (paused) R.string.notif_paused else R.string.notif_recording))
            .setContentText(Recorder.state.value.deviceName.ifEmpty { getString(R.string.microphone) })
            .setOngoing(true)
            .setUsesChronometer(!paused)
            .setWhen(System.currentTimeMillis() - Recorder.state.value.elapsedMs)
            .setContentIntent(open)
            .addAction(0, getString(if (paused) R.string.resume else R.string.pause), action(if (paused) ACTION_RESUME else ACTION_PAUSE, 1))
            .addAction(0, getString(R.string.notif_stop), action(ACTION_STOP, 2))
            .build()
    }

    companion object {
        private const val CHANNEL = "recording"
        private const val NOTIFICATION_ID = 7
        private const val ACTION_STOP = "stop"
        private const val ACTION_PAUSE = "pause"
        private const val ACTION_RESUME = "resume"

        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, RecorderService::class.java))
    }
}
