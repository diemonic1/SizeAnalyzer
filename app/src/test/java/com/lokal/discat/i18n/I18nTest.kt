package com.lokal.discat.i18n

import com.lokal.discat.data.AppSort
import com.lokal.discat.data.Builtin
import com.lokal.discat.data.DupLevel
import com.lokal.discat.data.OTHER_FILES
import com.lokal.discat.ui.Lk
import com.lokal.discat.ui.PERMISSION_STEPS
import com.lokal.discat.ui.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** As Video Player's I18nTest: every phrase has a Russian translation, translations are well formed. */
class I18nTest {
    private fun ru(phrase: String, vararg vars: Pair<String, Any?>) = I18n.translate("ru", phrase, vars.toMap())
    private fun en(phrase: String, vararg vars: Pair<String, Any?>) = I18n.translate("en", phrase, vars.toMap())

    /** Every literal `t("…")` in the app's sources. */
    private fun literalPhrases(): Set<String> {
        val src = File("src/main/java")
        assertTrue("sources not found from ${File(".").absolutePath}", src.isDirectory)
        val call = Regex("""(?<![\w.])t\(\s*"((?:[^"\\]|\\.)*)"""")
        return src.walkTopDown().filter { it.extension == "kt" }
            .map { f -> f.readLines().filterNot { it.trimStart().let { l -> l.startsWith("*") || l.startsWith("/*") || l.startsWith("//") } }.joinToString("\n") }
            .flatMap { text -> call.findAll(text).map { it.groupValues[1] } }
            .toSet()
    }

    @Test
    fun sourcesHaveLiteralPhrases() {
        assertTrue(literalPhrases().size >= 10)
    }

    @Test
    fun everyLiteralPhraseHasARussianTranslation() {
        val missing = literalPhrases().filter { it !in Ru.texts }
        assertTrue("No Russian translation in i18n/Ru.kt for: $missing", missing.isEmpty())
    }

    @Test
    fun phrasesPassedInVariablesHaveTranslations() {
        val phrases = Builtin.entries.map { it.title } + AppSort.entries.map { it.title } + OTHER_FILES +
            SettingsSection.entries.map { it.title } + DupLevel.entries.map { it.title } + Lk.accents.map { it.name } + PERMISSION_STEPS
        val missing = phrases.filter { it !in Ru.texts }
        assertTrue("No Russian translation for: $missing", missing.isEmpty())
    }

    @Test
    fun translationsAreWellFormed() {
        for ((key, value) in Ru.texts) {
            if ('|' in key) assertTrue("$key: a plural key needs 3 Russian forms", value is List<*> && value.size == 3)
            else assertTrue("$key: a plain key needs a string", value is String && value.isNotBlank())
            val keyVars = Regex("\\{(\\w+)\\}").findAll(key).map { it.value }.toSet()
            val forms = if (value is List<*>) value.map { it.toString() } else listOf(value.toString())
            for (f in forms) assertEquals("$key → $f: placeholders", keyVars, Regex("\\{(\\w+)\\}").findAll(f).map { it.value }.toSet())
        }
    }

    @Test
    fun plurals() {
        assertEquals("1 file", en("{n} file|{n} files", "n" to 1))
        assertEquals("3 files", en("{n} file|{n} files", "n" to 3))
        assertEquals("21 файл", ru("{n} file|{n} files", "n" to 21))
        assertEquals("3 файла", ru("{n} file|{n} files", "n" to 3))
        assertEquals("14 дней", ru("{n} day|{n} days", "n" to 14L))
        assertEquals("Настройки", ru("Settings"))
        assertEquals("Settings", en("Settings"))
    }
}
