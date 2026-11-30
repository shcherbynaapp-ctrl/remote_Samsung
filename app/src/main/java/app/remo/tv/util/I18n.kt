package app.remo.tv.util

import android.content.Context
import org.json.JSONObject
import java.util.Locale

/**
 * Lightweight localisation. Source strings in the code are Russian; each other language is a
 * JSON dictionary in assets/i18n/<code>.json that maps the Russian text to its translation.
 * Missing entries fall back to the source text, so a gap never breaks the UI.
 */
object I18n {
    data class Lang(val code: String, val native: String, val english: String)

    val languages = listOf(
        Lang("en", "English", "English"),
        Lang("es", "Español", "Spanish"),
        Lang("pt", "Português", "Portuguese"),
        Lang("fr", "Français", "French"),
        Lang("de", "Deutsch", "German"),
        Lang("it", "Italiano", "Italian"),
        Lang("tr", "Türkçe", "Turkish"),
        Lang("pl", "Polski", "Polish"),
        Lang("uk", "Українська", "Ukrainian"),
        Lang("ru", "Русский", "Russian"),
    )

    @Volatile var code: String = "ru"
        private set
    @Volatile private var dict: Map<String, String> = emptyMap()
    private var appContext: Context? = null
    private val cache = HashMap<String, Map<String, String>>()

    fun init(context: Context) { appContext = context.applicationContext }

    /** Device language if we support it, otherwise English. */
    fun systemDefault(): String {
        val l = Locale.getDefault().language.let { if (it == "be") "ru" else it }
        return languages.firstOrNull { it.code == l }?.code ?: "en"
    }

    fun set(lang: String) {
        if (lang == code && (lang == "ru" || dict.isNotEmpty())) return
        dict = if (lang == "ru") emptyMap() else load(lang)
        code = lang
    }

    private fun load(lang: String): Map<String, String> = synchronized(cache) {
        cache.getOrPut(lang) {
            val ctx = appContext ?: return@getOrPut emptyMap()
            runCatching {
                val o = JSONObject(ctx.assets.open("i18n/$lang.json").bufferedReader().use { it.readText() })
                buildMap { o.keys().forEach { k -> put(k, o.getString(k)) } }
            }.getOrDefault(emptyMap())
        }
    }

    fun lookup(s: String): String = dict[s] ?: s
}

/** Translates [s] (Russian source) and fills {0}, {1}… with [args]. */
fun tr(s: String, vararg args: Any?): String {
    var r = I18n.lookup(s)
    args.forEachIndexed { i, a -> r = r.replace("{$i}", a.toString()) }
    return r
}
