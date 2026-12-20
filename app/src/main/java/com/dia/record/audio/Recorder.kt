package com.dia.record.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.dia.record.R
import com.dia.record.RecordApp
import com.dia.record.data.AppSettings
import com.dia.record.data.Recording
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

enum class RecStatus { IDLE, STARTING, RECORDING, PAUSED }

data class RecState(
    val status: RecStatus = RecStatus.IDLE,
    val elapsedMs: Long = 0,
    /** Последние уровни сигнала 0..1 для живой волны, новые в конце; в стерео — левого канала. */
    val levels: List<Float> = emptyList(),
    /** Уровни правого канала; пусто, если запись моно. */
    val levelsRight: List<Float> = emptyList(),
    val clipping: Boolean = false,
    val deviceName: String = "",
    /** Что реально пишется: например «M4A · 44.1 кГц · стерео». */
    val config: String = "",
    val error: String? = null,
    /** id последней сохранённой записи — экран записи открывает её после остановки. */
    val savedId: String? = null,
)

/**
 * Запись с AudioRecord: PCM проходит через программное усиление и уходит в кодировщик
 * выбранного формата. Так усиление и индикатор уровня одинаково работают для любого формата.
 * Поток записи живёт здесь, а RecorderService только держит приложение на переднем плане.
 */
object Recorder {
    private const val TAG = "Recorder"
    private const val WAVE_POINTS = 120

    private val _state = MutableStateFlow(RecState())
    val state: StateFlow<RecState> = _state.asStateFlow()

    @Volatile private var gain = 1f
    @Volatile private var paused = false
    @Volatile private var running = false
    private var thread: Thread? = null

    fun setGainDb(db: Float) { gain = 10f.pow(db / 20f) }

    fun pause() { if (running) { paused = true; _state.value = _state.value.copy(status = RecStatus.PAUSED) } }
    fun resume() { if (running) { paused = false; _state.value = _state.value.copy(status = RecStatus.RECORDING) } }

    fun stop() { running = false }

    fun clearSaved() { _state.value = _state.value.copy(savedId = null, error = null) }

    fun start(context: Context, settings: AppSettings, onFinished: () -> Unit) {
        if (running) return
        running = true
        paused = false
        setGainDb(settings.gainDb)
        _state.value = RecState(status = RecStatus.STARTING)
        thread = Thread({
            try {
                record(context.applicationContext, settings)
            } catch (e: Throwable) {
                Log.e(TAG, "recording failed", e)
                _state.value = _state.value.copy(status = RecStatus.IDLE, error = e.message ?: e.javaClass.simpleName)
            } finally {
                running = false
                onFinished()
            }
        }, "recorder").apply { priority = Thread.MAX_PRIORITY; start() }
    }

    @SuppressLint("MissingPermission")
    private fun record(ctx: Context, s: AppSettings) {
        val am = ctx.getSystemService(AudioManager::class.java)
        var device = findDevice(ctx, s.deviceKey)
        val previousMode = am.mode
        // Гарнитура подключена, но Android сейчас держит звонковый канал на другой:
        // переключаем его через внутренний звонок и ждём, пока появится её микрофон.
        val scoAddr = scoAddress(s.deviceKey)
        val viaCall = device == null && scoAddr != null && BluetoothCall.start(ctx, scoAddr)
        if (viaCall) device = waitForSco(am, scoAddr!!)
        val bluetooth = viaCall || device?.isBluetoothMic() == true
        if (bluetooth && !viaCall) routeBluetooth(am, device!!)

        try {
            // Гарнитура по Bluetooth (HFP) отдаёт только моно 16 кГц, больше просить бессмысленно.
            val channels = if (s.stereo && !bluetooth) 2 else 1
            val wantedRate = if (bluetooth) 16000 else s.sampleRate
            val rates = (listOf(wantedRate) + s.format.sampleRates.sortedByDescending { it }).distinct()
                .filter { it in s.format.sampleRates }
            val source = if (bluetooth) MediaRecorder.AudioSource.VOICE_COMMUNICATION else MediaRecorder.AudioSource.MIC

            var rec: AudioRecord? = null
            var rate = 0
            var ch = channels
            loop@ for (c in listOf(channels, 1).distinct()) for (r in rates) {
                val mask = if (c == 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
                val min = AudioRecord.getMinBufferSize(r, mask, AudioFormat.ENCODING_PCM_16BIT)
                if (min <= 0) continue
                val ar = runCatching {
                    AudioRecord(source, r, mask, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 4, r * c * 2 / 5))
                }.getOrNull()
                if (ar?.state == AudioRecord.STATE_INITIALIZED) { rec = ar; rate = r; ch = c; break@loop }
                ar?.release()
            }
            val ar = rec ?: error(ctx.getString(R.string.err_mic_busy))
            if (device != null) ar.preferredDevice = device

            val time = Date()
            val id = UUID.randomUUID().toString()
            val fileName = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(time) + "." + s.format.ext
            val file = File(RecordApp.library.audioDir, fileName)
            val sink = openSink(file, s.format, rate, ch, s.bitrateKbps)

            ar.startRecording()
            val routed: AudioDeviceInfo? = ar.routedDevice
            val devName = (routed ?: device)?.let { d -> listMics(ctx).firstOrNull { it.key == deviceKey(d) }?.name ?: d.productName.toString() }
                ?: ctx.getString(R.string.phone_mic)
            val cfg = buildString {
                append(s.format.ext.uppercase()); append(" · ")
                append(com.dia.record.ui.khz(ctx, rate)); append(" · ")
                append(ctx.getString(if (ch == 2) R.string.stereo else R.string.mono))
            }
            _state.value = RecState(status = RecStatus.RECORDING, deviceName = devName, config = cfg)

            val buf = ShortArray(rate * ch / 20) // 50 мс
            var frames = 0L
            val levels = ArrayDeque<Float>()
            val levelsRight = ArrayDeque<Float>()
            var clipUntil = 0L
            try {
                while (running) {
                    val n = ar.read(buf, 0, buf.size)
                    if (n <= 0) { if (n < 0) error(ctx.getString(R.string.err_mic_read, n)); continue }
                    if (paused) continue
                    val g = gain
                    // В стерео сэмплы идут через один: чётные — левый канал, нечётные — правый.
                    var peak = 0
                    var peakRight = 0
                    for (i in 0 until n) {
                        val v = (buf[i] * g).roundToInt().coerceIn(-32768, 32767)
                        buf[i] = v.toShort()
                        val a = abs(v)
                        if (ch == 2 && i % 2 == 1) { if (a > peakRight) peakRight = a } else if (a > peak) peak = a
                    }
                    sink.write(buf, n)
                    frames += n / ch
                    if (maxOf(peak, peakRight) >= 32700) clipUntil = frames + rate // красный индикатор держится секунду
                    levels.addLast(peak / 32768f)
                    if (levels.size > WAVE_POINTS) levels.removeFirst()
                    if (ch == 2) {
                        levelsRight.addLast(peakRight / 32768f)
                        if (levelsRight.size > WAVE_POINTS) levelsRight.removeFirst()
                    }
                    _state.value = _state.value.copy(
                        elapsedMs = frames * 1000 / rate,
                        levels = levels.toList(),
                        levelsRight = levelsRight.toList(),
                        clipping = frames < clipUntil,
                    )
                }
            } finally {
                runCatching { ar.stop() }
                ar.release()
                sink.close()
            }

            val durationMs = frames * 1000 / rate
            if (durationMs < 300) {
                file.delete()
                _state.value = RecState()
                return
            }
            val title = ctx.getString(R.string.rec_default_title, SimpleDateFormat("HH:mm", Locale.getDefault()).format(time))
            RecordApp.library.add(
                Recording(
                    id = id, fileName = fileName, title = title, createdAt = time.time, durationMs = durationMs,
                    format = s.format, sampleRate = rate, channels = ch, deviceName = devName,
                )
            )
            _state.value = RecState(savedId = id)
        } finally {
            if (viaCall) BluetoothCall.end()
            else if (bluetooth) releaseBluetooth(am, previousMode)
        }
    }

    /** Микрофон гарнитуры [address] появляется среди устройств ввода с задержкой после переключения. */
    private fun waitForSco(am: AudioManager, address: String): AudioDeviceInfo? {
        val until = System.currentTimeMillis() + 3000
        while (System.currentTimeMillis() < until) {
            am.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO && Build.VERSION.SDK_INT >= 28 && it.address == address
            }?.let { return it }
            Thread.sleep(100)
        }
        return null
    }

    /** Включает голосовой канал SCO, без него Bluetooth-микрофон молчит. */
    @Suppress("DEPRECATION")
    private fun routeBluetooth(am: AudioManager, mic: AudioDeviceInfo) {
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= 31) {
            val target = am.availableCommunicationDevices.firstOrNull {
                it.type == mic.type && it.address == mic.address
            } ?: am.availableCommunicationDevices.firstOrNull { it.type == mic.type }
            if (target != null) am.setCommunicationDevice(target)
        } else {
            am.startBluetoothSco()
            am.isBluetoothScoOn = true
            // Канал поднимается асинхронно; ждём до 3 секунд, иначе первые слова потеряются.
            val until = System.currentTimeMillis() + 3000
            while (!am.isBluetoothScoOn && System.currentTimeMillis() < until) Thread.sleep(100)
            Thread.sleep(300)
        }
    }

    @Suppress("DEPRECATION")
    private fun releaseBluetooth(am: AudioManager, previousMode: Int) {
        if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice()
        else { am.isBluetoothScoOn = false; am.stopBluetoothSco() }
        am.mode = previousMode
    }
}
