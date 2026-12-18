package com.dia.record.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.dia.record.data.AudioFormatType
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Принимает 16-битный PCM (каналы чередуются) и пишет его в файл. */
interface PcmSink {
    fun write(pcm: ShortArray, count: Int)
    fun close()
}

fun openSink(file: File, format: AudioFormatType, sampleRate: Int, channels: Int, bitrateKbps: Int): PcmSink =
    when (format) {
        AudioFormatType.WAV -> WavSink(file, sampleRate, channels)
        AudioFormatType.M4A -> CodecSink(
            file, MediaFormat.MIMETYPE_AUDIO_AAC, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
            sampleRate, channels, bitrateKbps * 1000,
        )
        AudioFormatType.OGG -> CodecSink(
            // MUXER_OUTPUT_OGG = 4, есть с API 29; формат недоступен на старых версиях (см. supported).
            file, MediaFormat.MIMETYPE_AUDIO_OPUS, 4, sampleRate, channels, bitrateKbps * 1000,
        )
    }

class WavSink(file: File, private val sampleRate: Int, private val channels: Int) : PcmSink {
    private val out = RandomAccessFile(file, "rw").apply { setLength(0); write(ByteArray(44)) }
    private var dataBytes = 0L
    private var buf = ByteArray(0)

    override fun write(pcm: ShortArray, count: Int) {
        if (buf.size < count * 2) buf = ByteArray(count * 2)
        for (i in 0 until count) {
            val s = pcm[i].toInt()
            buf[i * 2] = s.toByte()
            buf[i * 2 + 1] = (s shr 8).toByte()
        }
        out.write(buf, 0, count * 2)
        dataBytes += count * 2
    }

    override fun close() {
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt((36 + dataBytes).toInt()).put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(channels.toShort())
        h.putInt(sampleRate).putInt(sampleRate * channels * 2).putShort((channels * 2).toShort()).putShort(16)
        h.put("data".toByteArray()).putInt(dataBytes.toInt())
        out.seek(0)
        out.write(h.array())
        out.close()
    }
}

/** Сжатие через MediaCodec (AAC или Opus) с упаковкой в контейнер MediaMuxer. */
class CodecSink(
    file: File, mime: String, muxerFormat: Int,
    private val sampleRate: Int, private val channels: Int, bitrate: Int,
) : PcmSink {
    private val codec: MediaCodec = MediaCodec.createEncoderByType(mime)
    private val muxer = MediaMuxer(file.absolutePath, muxerFormat)
    private val info = MediaCodec.BufferInfo()
    private var track = -1
    private var muxerStarted = false
    private var framesIn = 0L

    init {
        val fmt = MediaFormat.createAudioFormat(mime, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
            if (mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            }
        }
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
    }

    override fun write(pcm: ShortArray, count: Int) {
        var offset = 0
        while (offset < count) {
            val idx = codec.dequeueInputBuffer(10_000)
            if (idx < 0) { drain(false); continue }
            val buf = codec.getInputBuffer(idx)!!.order(ByteOrder.LITTLE_ENDIAN)
            buf.clear()
            // Кладём целое число кадров (по сэмплу на каждый канал), чтобы метки времени не плыли.
            val n = minOf(count - offset, buf.remaining() / 2 / channels * channels)
            buf.asShortBuffer().put(pcm, offset, n)
            codec.queueInputBuffer(idx, 0, n * 2, ptsUs(), 0)
            framesIn += n / channels
            offset += n
            drain(false)
        }
    }

    private fun ptsUs() = framesIn * 1_000_000L / sampleRate

    private fun drain(endOfStream: Boolean) {
        while (true) {
            val idx = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000 else 0)
            when {
                idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }
                idx >= 0 -> {
                    val out = codec.getOutputBuffer(idx)!!
                    val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (!isConfig && info.size > 0 && muxerStarted) {
                        out.position(info.offset); out.limit(info.offset + info.size)
                        muxer.writeSampleData(track, out, info)
                    }
                    codec.releaseOutputBuffer(idx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    override fun close() {
        try {
            var idx: Int
            do { idx = codec.dequeueInputBuffer(10_000); if (idx < 0) drain(false) } while (idx < 0)
            codec.queueInputBuffer(idx, 0, 0, ptsUs(), MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true)
        } finally {
            codec.stop(); codec.release()
            if (muxerStarted) muxer.stop()
            muxer.release()
        }
    }
}
