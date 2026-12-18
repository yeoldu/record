package com.dia.record.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import com.dia.record.RecordApp

/**
 * Кнопка гарнитуры: нажатие начинает запись, следующее — останавливает.
 *
 * Android отдаёт медиакнопки сессии приложения, которое последним проигрывало звук.
 * Поэтому при активации сессии проигрываем 100 мс тишины — иначе кнопку перехватит
 * музыкальный плеер. Начать запись можно, пока приложение на экране: из фона Android 14
 * не даёт включать микрофон. Остановить можно всегда, пока идёт запись.
 */
object HeadsetButtons {
    private var session: MediaSession? = null
    private var holders = 0
    @Volatile var appVisible = false
    private var lastPress = 0L

    /** Вызывают экран (когда виден) и сервис записи; сессия живёт, пока есть хоть один держатель. */
    @Synchronized
    fun acquire(ctx: Context) {
        holders++
        if (!RecordApp.settings.value.headsetButton) return
        val s = session ?: MediaSession(ctx.applicationContext, "Record").also { session = it }
        s.setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(intent: Intent): Boolean {
                @Suppress("DEPRECATION")
                val ev = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
                if (ev.keyCode !in keys) return false
                if (ev.action == KeyEvent.ACTION_DOWN && ev.repeatCount == 0) toggle(ctx.applicationContext)
                return true
            }
        })
        updateState()
        if (!s.isActive) {
            s.isActive = true
            playSilence()
        }
    }

    @Synchronized
    fun release() {
        holders = (holders - 1).coerceAtLeast(0)
        if (holders == 0) { session?.release(); session = null }
    }

    /** Включение или выключение в настройках вступает в силу сразу. */
    @Synchronized
    fun refresh(ctx: Context) {
        val enabled = RecordApp.settings.value.headsetButton
        if (!enabled) { session?.release(); session = null }
        else if (holders > 0 && session == null) { holders--; acquire(ctx) }
    }

    fun updateState() {
        val recording = Recorder.state.value.status != RecStatus.IDLE
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP)
                .setState(if (recording) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, 0, 1f)
                .build()
        )
    }

    private fun toggle(ctx: Context) {
        // Некоторые гарнитуры шлют нажатие дважды (HEADSETHOOK и PLAY_PAUSE) — склеиваем.
        val now = SystemClock.elapsedRealtime()
        if (now - lastPress < 600) return
        lastPress = now
        if (Recorder.state.value.status != RecStatus.IDLE) {
            Recorder.stop()
            vibrate(ctx, longArrayOf(0, 60, 120, 60))
        } else if (appVisible &&
            ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        ) {
            vibrate(ctx, longArrayOf(0, 90))
            RecorderService.start(ctx)
        }
    }

    private fun vibrate(ctx: Context, pattern: LongArray) {
        @Suppress("DEPRECATION")
        val v = ctx.getSystemService(Vibrator::class.java) ?: return
        v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun playSilence() = Thread {
        runCatching {
            val rate = 16000
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(rate / 10 * 2)
                .build()
            track.write(ShortArray(rate / 10), 0, rate / 10)
            track.play()
            Thread.sleep(200)
            track.stop(); track.release()
        }
    }.start()

    private val keys = setOf(
        KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP,
    )
}
