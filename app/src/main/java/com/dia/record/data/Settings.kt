package com.dia.record.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioFormatType(val ext: String, val mime: String) {
    M4A("m4a", "audio/mp4"),
    OGG("ogg", "audio/ogg"),
    WAV("wav", "audio/wav");

    /** Opus в OGG пишет только MediaMuxer с Android 10. */
    val supported: Boolean get() = this != OGG || Build.VERSION.SDK_INT >= 29

    /** Частоты, которые принимает кодировщик этого формата. */
    val sampleRates: List<Int>
        get() = when (this) {
            OGG -> listOf(16000, 24000, 48000)
            else -> listOf(16000, 22050, 44100, 48000)
        }

    val hasBitrate: Boolean get() = this != WAV
}

enum class Engine { GROQ, LOCAL }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    /**
     * Ключ микрофона «тип|адрес|имя» (см. deviceKey); пусто — микрофон, который выберет система.
     * Не id: Android выдаёт гарнитуре новый id при каждом переподключении.
     */
    val deviceKey: String = "",
    val format: AudioFormatType = AudioFormatType.M4A,
    val sampleRate: Int = 44100,
    val stereo: Boolean = false,
    val gainDb: Float = 0f,
    val bitrateKbps: Int = 128,
    val engine: Engine = Engine.GROQ,
    val groqKey: String = "",
    val groqModel: String = "whisper-large-v3-turbo",
    /** Код языка речи (см. speechLanguages); пусто — Groq определит сам. Vosk берёт модель этого языка. */
    val language: String = "ru",
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Кнопка на гарнитуре (play/pause или «ответить») начинает и останавливает запись. */
    val headsetButton: Boolean = true,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val value: AppSettings get() = _state.value

    fun update(block: (AppSettings) -> AppSettings) {
        val next = block(_state.value)
        _state.value = next
        save(next)
    }

    private fun load(): AppSettings {
        val d = AppSettings()
        val format = runCatching { AudioFormatType.valueOf(prefs.getString("format", d.format.name)!!) }
            .getOrDefault(d.format).takeIf { it.supported } ?: d.format
        return AppSettings(
            deviceKey = prefs.getString("deviceKey", d.deviceKey)!!,
            format = format,
            sampleRate = prefs.getInt("sampleRate", d.sampleRate),
            stereo = prefs.getBoolean("stereo", d.stereo),
            gainDb = prefs.getFloat("gainDb", d.gainDb),
            bitrateKbps = prefs.getInt("bitrate", d.bitrateKbps),
            engine = runCatching { Engine.valueOf(prefs.getString("engine", d.engine.name)!!) }.getOrDefault(d.engine),
            groqKey = prefs.getString("groqKey", d.groqKey)!!,
            groqModel = prefs.getString("groqModel", d.groqModel)!!,
            language = prefs.getString("language", d.language)!!,
            headsetButton = prefs.getBoolean("headsetButton", d.headsetButton),
            theme = runCatching { ThemeMode.valueOf(prefs.getString("theme", d.theme.name)!!) }.getOrDefault(d.theme),
        )
    }

    private fun save(s: AppSettings) {
        prefs.edit()
            .putString("deviceKey", s.deviceKey)
            .putString("format", s.format.name)
            .putInt("sampleRate", s.sampleRate)
            .putBoolean("stereo", s.stereo)
            .putFloat("gainDb", s.gainDb)
            .putInt("bitrate", s.bitrateKbps)
            .putString("engine", s.engine.name)
            .putString("groqKey", s.groqKey)
            .putString("groqModel", s.groqModel)
            .putString("language", s.language)
            .putBoolean("headsetButton", s.headsetButton)
            .putString("theme", s.theme.name)
            .apply()
    }
}
