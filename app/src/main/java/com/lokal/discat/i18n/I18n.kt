package com.lokal.discat.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Interface texts in Russian and English, as in Video Player (i18n/I18n.kt, copied as is):
 *
 * - the key is the English phrase; the Russian text is in [Ru] (missing → the English phrase);
 * - `{name}` in a phrase is filled from the vars (`t("Updated: {date}", "date" to d)`), unknown ones stay;
 * - a plural key is `"{n} video|{n} videos"`: in English `count`/`n` == 1 picks the first form, in Russian
 *   the value is a list of 3 forms (1 / 2–4 / 5+, [ruPluralIndex]).
 * `I18nTest` fails when a literal `t("…")` in the sources has no Russian translation. Phrases passed in a
 * variable (`t(item.label)`) the test can't see — check their translations yourself.
 */
object I18n {
    const val DEFAULT = "ru"
    val LANGUAGES = listOf("ru", "en")

    /** Snapshot state: changing it redraws every text at once (Settings → Язык); the first start picks the system language. */
    var language by mutableStateOf(DEFAULT)

    /** PC ruPluralIndex: 0 for 1, 21, 31…; 1 for 2–4 (not 12–14); 2 otherwise. */
    fun ruPluralIndex(n: Long): Int {
        val a = kotlin.math.abs(n)
        val m10 = a % 10
        val m100 = a % 100
        return when {
            m10 == 1L && m100 != 11L -> 0
            m10 in 2..4 && m100 !in 12..14 -> 1
            else -> 2
        }
    }

    fun translate(lang: String, phrase: String, vars: Map<String, Any?> = emptyMap()): String {
        val count = (vars["count"] ?: vars["n"]) as? Number
        val ru = if (lang == "ru") Ru.texts[phrase] else null
        val text = when {
            ru is List<*> -> ru.getOrNull(ruPluralIndex(count?.toLong() ?: 0))?.toString() ?: phrase
            ru is String -> ru
            else -> {
                val forms = phrase.split('|')
                if (forms.size > 1) forms[if (count?.toLong() == 1L) 0 else 1] else phrase
            }
        }
        if (vars.isEmpty()) return text
        return Regex("\\{(\\w+)\\}").replace(text) { m ->
            if (vars.containsKey(m.groupValues[1])) vars[m.groupValues[1]].toString() else m.value
        }
    }
}

/** The text [phrase] in the current language, `{name}` filled from [vars] (see [I18n]). */
fun t(phrase: String, vararg vars: Pair<String, Any?>): String = I18n.translate(I18n.language, phrase, vars.toMap())
