package com.dia.record.transcribe

import android.content.Context
import android.media.MediaFormat
import android.media.MediaMuxer
import com.dia.record.audio.CodecSink
import com.dia.record.audio.decodeToMono
import com.dia.record.data.AppSettings
import com.dia.record.data.Engine
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/** Прогресс расшифровки: текст для пользователя и доля 0..1 (null — неизвестно). */
typealias Progress = (String, Float?) -> Unit

data class TranscriptResult(val text: String, val source: String)

object Transcriber {
    /** Расшифровывает файл движком из настроек. Блокирующий вызов: запускать не на главном потоке. */
    fun run(ctx: Context, file: File, durationMs: Long, s: AppSettings, progress: Progress): TranscriptResult =
        when (s.engine) {
            Engine.GROQ -> TranscriptResult(Groq.transcribe(ctx, file, durationMs, s, progress), "groq:${s.groqModel}")
            Engine.LOCAL -> TranscriptResult(Vosk.transcribe(ctx, file, durationMs, s.voskModel, progress), "vosk:${s.voskModel}")
        }
}

object Groq {
    const val KEYS_URL = "https://console.groq.com/keys"
    private const val ENDPOINT = "https://api.groq.com/openai/v1/audio/transcriptions"
    /** Бесплатный тариф Groq принимает файлы до 25 МБ; оставляем запас. */
    private const val MAX_BYTES = 24L * 1024 * 1024
    private const val CHUNK_MS = 10 * 60 * 1000L

    val models = listOf(
        "whisper-large-v3-turbo" to "Whisper Large v3 Turbo · быстрее",
        "whisper-large-v3" to "Whisper Large v3 · точнее",
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.MINUTES)
        .readTimeout(5, TimeUnit.MINUTES)
        .build()

    fun transcribe(ctx: Context, file: File, durationMs: Long, s: AppSettings, progress: Progress): String {
        if (s.groqKey.isBlank()) throw IOException("Добавьте ключ Groq API в настройках")
        if (file.length() <= MAX_BYTES) {
            progress("Отправка в Groq…", null)
            return send(file, s)
        }
        // Большой файл: пережимаем в M4A 16 кГц моно кусками по 10 минут и отправляем по очереди.
        val parts = splitToM4a(ctx, file, durationMs, progress)
        try {
            return parts.mapIndexed { i, part ->
                progress("Расшифровка части ${i + 1} из ${parts.size}…", (i + 0.5f) / parts.size)
                send(part, s)
            }.joinToString("\n\n")
        } finally {
            parts.forEach { it.delete() }
        }
    }

    private fun send(file: File, s: AppSettings): String {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", file.name, file.asRequestBody("application/octet-stream".toMediaType()))
            .addFormDataPart("model", s.groqModel)
            .addFormDataPart("response_format", "json")
            .addFormDataPart("temperature", "0")
            .apply { if (s.language.isNotBlank()) addFormDataPart("language", s.language) }
            .build()
        val req = Request.Builder().url(ENDPOINT).header("Authorization", "Bearer ${s.groqKey.trim()}").post(body).build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrNull()
                throw IOException(
                    when (resp.code) {
                        401 -> "Groq не принял ключ. Проверьте его в настройках."
                        413 -> "Файл слишком большой для Groq."
                        429 -> "Превышен лимит Groq. Попробуйте позже."
                        else -> "Groq: ${msg ?: "ошибка ${resp.code}"}"
                    }
                )
            }
            return JSONObject(text).optString("text").trim()
        }
    }

    private fun splitToM4a(ctx: Context, file: File, durationMs: Long, progress: Progress): List<File> {
        val rate = 16000
        val parts = mutableListOf<File>()
        var sink: CodecSink? = null
        var inPart = 0L
        var total = 0L
        val perPart = CHUNK_MS * rate / 1000
        try {
            decodeToMono(file, rate) { pcm, n ->
                var off = 0
                while (off < n) {
                    if (sink == null) {
                        val f = File(ctx.cacheDir, "groq_part_${parts.size}.m4a")
                        parts += f
                        sink = CodecSink(f, MediaFormat.MIMETYPE_AUDIO_AAC, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4, rate, 1, 48_000)
                        inPart = 0
                    }
                    val take = minOf(n - off, (perPart - inPart).toInt())
                    sink!!.write(pcm.copyOfRange(off, off + take), take)
                    off += take; inPart += take; total += take
                    if (inPart >= perPart) { sink!!.close(); sink = null }
                }
                if (durationMs > 0) progress("Подготовка файла…", (total * 1000f / rate / durationMs * 0.3f).coerceAtMost(0.3f))
            }
        } finally {
            sink?.close()
        }
        return parts
    }
}

object Vosk {
    data class VoskModel(val code: String, val label: String, val url: String, val sizeMb: Int)

    val models = listOf(
        VoskModel("ru", "Русский", "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip", 45),
        VoskModel("en", "English", "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip", 40),
        VoskModel("ko", "한국어", "https://alphacephei.com/vosk/models/vosk-model-small-ko-0.22.zip", 82),
    )

    private val http = OkHttpClient.Builder().readTimeout(2, TimeUnit.MINUTES).build()

    fun dir(ctx: Context, code: String) = File(ctx.filesDir, "vosk/$code")
    fun isInstalled(ctx: Context, code: String) = File(dir(ctx, code), "ready").exists()

    fun delete(ctx: Context, code: String) { dir(ctx, code).deleteRecursively() }

    /** Скачивает zip модели и распаковывает его без верхней папки архива. */
    fun download(ctx: Context, code: String, progress: (Float) -> Unit) {
        val m = models.first { it.code == code }
        val target = dir(ctx, code)
        target.deleteRecursively()
        val tmp = File(ctx.cacheDir, "vosk_$code.zip")
        try {
            http.newCall(Request.Builder().url(m.url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Не удалось скачать модель: ${resp.code}")
                val body = resp.body!!
                val total = body.contentLength().takeIf { it > 0 } ?: (m.sizeMb * 1024L * 1024)
                body.byteStream().use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n); done += n
                            progress((done.toFloat() / total * 0.9f).coerceAtMost(0.9f))
                        }
                    }
                }
            }
            ZipInputStream(tmp.inputStream().buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val rel = e.name.substringAfter('/', "")
                    if (rel.isEmpty()) continue
                    val out = File(target, rel)
                    if (!out.canonicalPath.startsWith(target.canonicalPath)) continue // защита от «../» в архиве
                    if (e.isDirectory) out.mkdirs() else { out.parentFile?.mkdirs(); out.outputStream().use { zip.copyTo(it) } }
                }
            }
            File(target, "ready").writeText(m.url)
            progress(1f)
        } catch (e: Exception) {
            target.deleteRecursively()
            throw e
        } finally {
            tmp.delete()
        }
    }

    fun transcribe(ctx: Context, file: File, durationMs: Long, code: String, progress: Progress): String {
        if (!isInstalled(ctx, code)) throw IOException("Скачайте модель для локальной расшифровки в настройках")
        progress("Загрузка модели…", null)
        val model = Model(dir(ctx, code).absolutePath)
        val rec = Recognizer(model, 16000f)
        val parts = mutableListOf<String>()
        var samples = 0L
        try {
            decodeToMono(file, 16000) { pcm, n ->
                if (rec.acceptWaveForm(pcm, n)) JSONObject(rec.result).optString("text").takeIf { it.isNotBlank() }?.let(parts::add)
                samples += n
                if (durationMs > 0) progress("Расшифровка на телефоне…", (samples / 16f / durationMs).coerceAtMost(1f))
            }
            JSONObject(rec.finalResult).optString("text").takeIf { it.isNotBlank() }?.let(parts::add)
        } finally {
            rec.close(); model.close()
        }
        // Vosk отдаёт фразы без знаков препинания: делаем из каждой предложение.
        return parts.joinToString(" ") { p -> p.replaceFirstChar { it.uppercase() } + "." }
    }
}
