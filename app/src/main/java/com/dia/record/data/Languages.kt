package com.dia.record.data

/**
 * Язык речи для расшифровки. code — код ISO 639-1, его принимает Whisper в Groq.
 * whisper — язык есть в Whisper (Groq); vosk — имя маленькой модели Vosk на alphacephei.com и её размер,
 * null — локально язык не распознаётся.
 */
data class SpeechLanguage(
    val code: String, val name: String, val vosk: String? = null, val voskMb: Int = 0, val whisper: Boolean = true,
) {
    val voskUrl: String? get() = vosk?.let { "https://alphacephei.com/vosk/models/vosk-model-small-$it.zip" }
}

/** Самые распространённые языки идут первыми, остальные — по алфавиту самоназваний. */
private val popular = listOf(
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
)

/** Остальные языки Whisper (коды как в Whisper) и языки, для которых есть модель Vosk. */
private val others = listOf(
    SpeechLanguage("af", "Afrikaans"),
    SpeechLanguage("am", "አማርኛ"),
    SpeechLanguage("ar", "العربية"),
    SpeechLanguage("as", "অসমীয়া"),
    SpeechLanguage("az", "Azərbaycan"),
    SpeechLanguage("ba", "Башҡорт"),
    SpeechLanguage("be", "Беларуская"),
    SpeechLanguage("bg", "Български"),
    SpeechLanguage("bn", "বাংলা"),
    SpeechLanguage("bo", "བོད་སྐད"),
    SpeechLanguage("br", "Brezhoneg"),
    SpeechLanguage("bs", "Bosanski"),
    SpeechLanguage("ca", "Català", "ca-0.4", 41),
    SpeechLanguage("cs", "Čeština", "cs-0.4-rhasspy", 43),
    SpeechLanguage("cy", "Cymraeg"),
    SpeechLanguage("da", "Dansk"),
    SpeechLanguage("el", "Ελληνικά"),
    SpeechLanguage("et", "Eesti"),
    SpeechLanguage("eu", "Euskara"),
    SpeechLanguage("fa", "فارسی", "fa-0.42", 50),
    SpeechLanguage("fi", "Suomi"),
    SpeechLanguage("fo", "Føroyskt"),
    SpeechLanguage("gl", "Galego"),
    SpeechLanguage("gu", "ગુજરાતી"),
    SpeechLanguage("ha", "Hausa"),
    SpeechLanguage("haw", "ʻŌlelo Hawaiʻi"),
    SpeechLanguage("he", "עברית"),
    SpeechLanguage("hi", "हिन्दी", "hi-0.22", 42),
    SpeechLanguage("hr", "Hrvatski"),
    SpeechLanguage("ht", "Kreyòl ayisyen"),
    SpeechLanguage("hu", "Magyar"),
    SpeechLanguage("hy", "Հայերեն"),
    SpeechLanguage("id", "Bahasa Indonesia"),
    SpeechLanguage("is", "Íslenska"),
    SpeechLanguage("jw", "Basa Jawa"),
    SpeechLanguage("ka", "ქართული", "ka-0.42", 43),
    SpeechLanguage("kk", "Қазақ тілі", "kz-0.42", 56),
    SpeechLanguage("km", "ខ្មែរ"),
    SpeechLanguage("kn", "ಕನ್ನಡ"),
    SpeechLanguage("ky", "Кыргызча", "ky-0.42", 48, whisper = false),
    SpeechLanguage("la", "Latina"),
    SpeechLanguage("lb", "Lëtzebuergesch"),
    SpeechLanguage("ln", "Lingála"),
    SpeechLanguage("lo", "ລາວ"),
    SpeechLanguage("lt", "Lietuvių"),
    SpeechLanguage("lv", "Latviešu"),
    SpeechLanguage("mg", "Malagasy"),
    SpeechLanguage("mi", "Māori"),
    SpeechLanguage("mk", "Македонски"),
    SpeechLanguage("ml", "മലയാളം"),
    SpeechLanguage("mn", "Монгол"),
    SpeechLanguage("mr", "मराठी"),
    SpeechLanguage("ms", "Bahasa Melayu"),
    SpeechLanguage("mt", "Malti"),
    SpeechLanguage("my", "မြန်မာ"),
    SpeechLanguage("ne", "नेपाली"),
    SpeechLanguage("nl", "Nederlands", "nl-0.22", 38),
    SpeechLanguage("nn", "Nynorsk"),
    SpeechLanguage("no", "Norsk"),
    SpeechLanguage("oc", "Occitan"),
    SpeechLanguage("pa", "ਪੰਜਾਬੀ"),
    SpeechLanguage("pl", "Polski", "pl-0.22", 50),
    SpeechLanguage("ps", "پښتو"),
    SpeechLanguage("ro", "Română"),
    SpeechLanguage("sa", "संस्कृतम्"),
    SpeechLanguage("sd", "سنڌي"),
    SpeechLanguage("si", "සිංහල"),
    SpeechLanguage("sk", "Slovenčina"),
    SpeechLanguage("sl", "Slovenščina"),
    SpeechLanguage("sn", "chiShona"),
    SpeechLanguage("so", "Soomaali"),
    SpeechLanguage("sq", "Shqip"),
    SpeechLanguage("sr", "Српски"),
    SpeechLanguage("su", "Basa Sunda"),
    SpeechLanguage("sv", "Svenska", "sv-rhasspy-0.15", 289),
    SpeechLanguage("sw", "Kiswahili"),
    SpeechLanguage("ta", "தமிழ்"),
    SpeechLanguage("te", "తెలుగు"),
    SpeechLanguage("tg", "Тоҷикӣ", "tg-0.22", 49),
    SpeechLanguage("th", "ไทย"),
    SpeechLanguage("tk", "Türkmen"),
    SpeechLanguage("tl", "Tagalog"),
    SpeechLanguage("tt", "Татар"),
    SpeechLanguage("ur", "اردو"),
    SpeechLanguage("uz", "Oʻzbekcha", "uz-0.22", 48),
    SpeechLanguage("vi", "Tiếng Việt", "vn-0.4", 32),
    SpeechLanguage("yi", "ייִדיש"),
    SpeechLanguage("yo", "Yorùbá"),
)

val speechLanguages = popular + others.sortedBy { it.name.lowercase() }

fun speechLanguage(code: String) = speechLanguages.firstOrNull { it.code == code }

/** Языки, которые может распознать движок: Groq — все языки Whisper, на телефоне — те, у которых есть модель Vosk. */
fun speechLanguagesFor(engine: Engine) = speechLanguages.filter { if (engine == Engine.GROQ) it.whisper else it.vosk != null }

/** Подходит ли выбранный язык движку. Пустой код — автоопределение, его умеет только Groq. */
fun languageFits(engine: Engine, code: String) =
    if (code.isEmpty()) engine == Engine.GROQ else speechLanguagesFor(engine).any { it.code == code }

/** Языки интерфейса: пусто — как в системе. */
val uiLanguages = listOf("" to null, "en" to "English", "ru" to "Русский", "uk" to "Українська", "ko" to "한국어", "ja" to "日本語", "zh" to "中文", "es" to "Español", "de" to "Deutsch", "fr" to "Français", "pt" to "Português", "it" to "Italiano", "tr" to "Türkçe")
