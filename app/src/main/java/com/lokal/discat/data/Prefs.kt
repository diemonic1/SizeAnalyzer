package com.lokal.discat.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lokal.discat.i18n.I18n
import java.util.Locale
import java.util.UUID

/** Settings (SharedPreferences) as Compose state: own categories, language, accent colour (as Video Player). */
object Prefs {
    private lateinit var sp: SharedPreferences

    var customs by mutableStateOf<List<CustomCategory>>(emptyList())
        private set

    /** Interface language: "ru" or "en"; until the user picks one — the system's (Russian → ru, else en). */
    var language by mutableStateOf(I18n.DEFAULT)
        private set

    /** Excluded folders (absolute paths): their files are not shown on the main page's tiles, only in categories. */
    var excluded by mutableStateOf<List<String>>(emptyList())
        private set

    /** Index in [com.lokal.discat.ui.Lk.accents]; 0 is soft pink (Video Player's default). */
    var accent by mutableIntStateOf(0)
        private set

    fun init(context: Context) {
        sp = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        customs = CustomCategory.fromJson(sp.getString("customs", null))
        language = sp.getString("language", null)?.takeIf { it in I18n.LANGUAGES } ?: systemLanguage()
        applyLanguage(language)
        accent = sp.getInt("accent", 0)
        excluded = runCatching { org.json.JSONArray(sp.getString("excluded", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
    }

    private fun systemLanguage(): String = if (Locale.getDefault().language == "ru") "ru" else "en"

    private fun applyLanguage(v: String) {
        I18n.language = v
        SizeFormat.english = v == "en"
    }

    fun saveLanguage(v: String) {
        if (v !in I18n.LANGUAGES) return
        language = v
        applyLanguage(v)
        sp.edit().putString("language", v).apply()
    }

    fun saveAccent(v: Int) {
        accent = v
        sp.edit().putInt("accent", v).apply()
    }

    private fun save(list: List<CustomCategory>) {
        customs = list
        sp.edit().putString("customs", CustomCategory.toJson(list)).apply()
        Store.onCustomsChanged()
    }

    fun addByExtensions(name: String, extensions: List<String>) =
        save(customs + CustomCategory(UUID.randomUUID().toString(), name.trim(), extensions))

    fun addByFolder(name: String, folder: String) =
        save(customs + CustomCategory(UUID.randomUUID().toString(), name.trim(), folder = folder.trimEnd('/')))

    fun remove(id: String) = save(customs.filterNot { it.id == id })

    /** A new name only: the files of the category stay the same, nothing is counted again. */
    fun rename(id: String, name: String) {
        customs = customs.map { if (it.id == id) it.copy(name = name.trim()) else it }
        sp.edit().putString("customs", CustomCategory.toJson(customs)).apply()
    }

    private fun saveExcluded(list: List<String>) {
        excluded = list
        sp.edit().putString("excluded", org.json.JSONArray(list).toString()).apply()
    }

    fun addExcluded(folder: String) {
        val f = folder.trimEnd('/')
        if (f !in excluded) saveExcluded(excluded + f)
    }

    fun removeExcluded(folder: String) = saveExcluded(excluded - folder)
}
