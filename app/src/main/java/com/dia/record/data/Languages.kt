package com.dia.record.data

/**
 * Язык речи для расшифровки. code — код ISO 639-1, его принимает Whisper в Groq.
 * vosk — имя маленькой модели Vosk на alphacephei.com и её размер; null — локально язык не распознаётся.
 */
data class SpeechLanguage(val code: String, val name: String, val vosk: String? = null, val voskMb: Int = 0) {
    val voskUrl: String? get() = vosk?.let { "https://alphacephei.com/vosk/models/vosk-model-small-$it.zip" }
}

/** Порядок: сначала самые распространённые, дальше по алфавиту самоназваний. Имена — на самом языке. */
val speechLanguages = listOf(
    SpeechLanguage("en", "English", "en-us-0.15", 39),
    SpeechLanguage("ru", "Русский", "ru-0.22", 44),
    SpeechLanguage("ko", "한국어", "ko-0.22", 82),
    SpeechLanguage("zh", "中文", "cn-0.22", 41),
    SpeechLanguage("ja", "日本語", "ja-0.22", 47),
    SpeechLanguage("es", "Español", "es-0.42", 37),
    SpeechLanguage("de", "Deutsch", "de-0.15", 44),
    SpeechLanguage("fr", "Français", "fr-0.22", 40),
    SpeechLanguage("pt", "Português", "pt-0.3", 30),
    SpeechLanguage("it", "Italiano", "it-0.22", 47),
    SpeechLanguage("uk", "Українська", "uk-v3-small", 137),
    SpeechLanguage("tr", "Türkçe", "tr-0.3", 35),
    SpeechLanguage("pl", "Polski", "pl-0.22", 50),
    SpeechLanguage("ar", "العربية"),
    SpeechLanguage("hi", "हिन्दी", "hi-0.22", 42),
    SpeechLanguage("be", "Беларуская"),
    SpeechLanguage("ca", "Català", "ca-0.4", 41),
    SpeechLanguage("cs", "Čeština", "cs-0.4-rhasspy", 43),
    SpeechLanguage("da", "Dansk"),
    SpeechLanguage("el", "Ελληνικά"),
    SpeechLanguage("fa", "فارسی", "fa-0.42", 50),
    SpeechLanguage("fi", "Suomi"),
    SpeechLanguage("he", "עברית"),
    SpeechLanguage("hu", "Magyar"),
    SpeechLanguage("id", "Bahasa Indonesia"),
    SpeechLanguage("ka", "ქართული", "ka-0.42", 43),
    SpeechLanguage("kk", "Қазақ тілі", "kz-0.42", 56),
    SpeechLanguage("ky", "Кыргызча", "ky-0.42", 48),
    SpeechLanguage("nl", "Nederlands", "nl-0.22", 38),
    SpeechLanguage("no", "Norsk"),
    SpeechLanguage("ro", "Română"),
    SpeechLanguage("sv", "Svenska", "sv-rhasspy-0.15", 289),
    SpeechLanguage("tg", "Тоҷикӣ", "tg-0.22", 49),
    SpeechLanguage("th", "ไทย"),
    SpeechLanguage("uz", "Oʻzbekcha", "uz-0.22", 48),
    SpeechLanguage("vi", "Tiếng Việt", "vn-0.4", 32),
)

fun speechLanguage(code: String) = speechLanguages.firstOrNull { it.code == code }

/** Языки интерфейса: пусто — как в системе. */
val uiLanguages = listOf("" to null, "en" to "English", "ru" to "Русский", "uk" to "Українська", "ko" to "한국어", "ja" to "日本語", "zh" to "中文", "es" to "Español", "de" to "Deutsch", "fr" to "Français", "pt" to "Português", "it" to "Italiano", "tr" to "Türkçe")
