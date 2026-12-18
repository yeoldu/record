package com.dia.record.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Читает аудиофайл любого из форматов приложения и отдаёт его кусками как моно PCM
 * с частотой [targetRate]. Нужен обеим расшифровкам: Vosk принимает только 16 кГц моно,
 * а для Groq большие файлы пережимаются в компактный M4A.
 */
fun decodeToMono(file: File, targetRate: Int = 16000, onChunk: (ShortArray, Int) -> Unit) {
    if (file.extension.equals("wav", true)) return decodeWav(file, targetRate, onChunk)

    val ex = MediaExtractor()
    ex.setDataSource(file.absolutePath)
    val trackIdx = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }
    ex.selectTrack(trackIdx)
    val fmt = ex.getTrackFormat(trackIdx)
    val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
    codec.configure(fmt, null, null, 0)
    codec.start()

    var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
    var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
    var resampler = Resampler(rate, targetRate)
    val info = MediaCodec.BufferInfo()
    var inputDone = false
    try {
        while (true) {
            if (!inputDone) {
                val i = codec.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val n = ex.readSampleData(codec.getInputBuffer(i)!!, 0)
                    if (n < 0) {
                        codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
                        ex.advance()
                    }
                }
            }
            val o = codec.dequeueOutputBuffer(info, 10_000)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                rate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                resampler = Resampler(rate, targetRate)
            } else if (o >= 0) {
                val buf = codec.getOutputBuffer(o)!!
                buf.position(info.offset); buf.limit(info.offset + info.size)
                val shorts = ShortArray(info.size / 2)
                buf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
                codec.releaseOutputBuffer(o, false)
                emit(shorts, shorts.size, channels, resampler, onChunk)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
    } finally {
        codec.stop(); codec.release(); ex.release()
    }
}

private fun decodeWav(file: File, targetRate: Int, onChunk: (ShortArray, Int) -> Unit) {
    RandomAccessFile(file, "r").use { f ->
        val header = ByteArray(44)
        f.readFully(header)
        val h = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val channels = h.getShort(22).toInt()
        val rate = h.getInt(24)
        val resampler = Resampler(rate, targetRate)
        val bytes = ByteArray(rate * channels * 2) // секунда за раз
        while (true) {
            val n = f.read(bytes)
            if (n <= 0) break
            val shorts = ShortArray(n / 2)
            ByteBuffer.wrap(bytes, 0, n).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
            emit(shorts, shorts.size, channels, resampler, onChunk)
        }
    }
}

private fun emit(pcm: ShortArray, count: Int, channels: Int, rs: Resampler, onChunk: (ShortArray, Int) -> Unit) {
    val frames = count / channels
    val mono = FloatArray(frames)
    for (i in 0 until frames) {
        var sum = 0
        for (c in 0 until channels) sum += pcm[i * channels + c]
        mono[i] = sum.toFloat() / channels
    }
    val out = rs.process(mono)
    if (out.isNotEmpty()) onChunk(out, out.size)
}

/** Линейная передискретизация, которая помнит хвост прошлого куска, чтобы на стыках не было щелчков. */
private class Resampler(private val from: Int, private val to: Int) {
    private val step = from.toDouble() / to
    private var pos = 0.0
    private var last = 0f

    fun process(input: FloatArray): ShortArray {
        if (from == to) return ShortArray(input.size) { input[it].toInt().coerceIn(-32768, 32767).toShort() }
        if (input.isEmpty()) return ShortArray(0)
        val out = ShortArray((input.size / step).toInt() + 2)
        var n = 0
        // pos считается от сэмпла last, который стоит перед input[0] (индекс -1).
        while (pos < input.size && n < out.size) {
            val p = pos - 1
            val i = kotlin.math.floor(p).toInt()
            val frac = (p - i).toFloat()
            val a = if (i < 0) last else input[i]
            val b = input[i + 1]
            out[n++] = (a + (b - a) * frac).toInt().coerceIn(-32768, 32767).toShort()
            pos += step
        }
        pos -= input.size
        last = input.last()
        return if (n == out.size) out else out.copyOf(n)
    }
}
