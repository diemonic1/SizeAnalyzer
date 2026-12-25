package com.lokal.discat.data

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Sizes and percents as the task wants them (pure logic, tested on the JVM).
 * Units are binary (1 ГБ = 1024³ bytes): StorageStatsManager gives a 256 GB phone as 2^38 bytes (checked on a
 * Samsung S24, 2026-11-29), and Samsung's settings and My Files show it as "256 ГБ".
 * Up to 1 ГБ — МБ (small files: КБ, Б), from 1 ГБ — ГБ to the hundredth; trailing zeros are dropped:
 * "2,2 ГБ", "255,13 ГБ", "256 ГБ", "893 МБ". In English: "2.2 GB" (units and the decimal point).
 */
object SizeFormat {
    const val KB = 1_024L
    const val MB = 1_024L * 1_024
    const val GB = 1_024L * 1_024 * 1_024

    /** English units and decimal point (Prefs sets it with the language). */
    @Volatile var english = false

    private fun unit(ru: String, en: String) = if (english) en else ru

    fun size(bytes: Long): String {
        val b = bytes.coerceAtLeast(0)
        return when {
            b >= GB -> number(b.toDouble() / GB, 2) + " " + unit("ГБ", "GB")
            b >= MB -> {
                val mb = b.toDouble() / MB
                // 893 МБ, 45,3 МБ, 2,47 МБ: about three significant digits.
                number(mb, if (mb >= 100) 0 else if (mb >= 10) 1 else 2) + " " + unit("МБ", "MB")
            }
            b >= KB -> number(b.toDouble() / KB, 0) + " " + unit("КБ", "KB")
            else -> "$b " + unit("Б", "B")
        }
    }

    /** The share of [part] in [whole] in percent (0 when [whole] is 0). */
    fun share(part: Long, whole: Long): Double = if (whole <= 0) 0.0 else part.toDouble() * 100.0 / whole

    /** "0,86 %": always two decimals. */
    fun percent(part: Long, whole: Long): String = percentOf(share(part, whole))

    fun percentOf(p: Double): String {
        val s = String.format(Locale.US, "%.2f", p)
        return (if (english) s else s.replace('.', ',')) + " %"
    }

    /** [value] rounded to [decimals], trailing zeros dropped, decimal comma (point in English). */
    fun number(value: Double, decimals: Int): String {
        if (decimals <= 0) return value.roundToLong().toString()
        val s = String.format(Locale.US, "%.${decimals}f", value).trimEnd('0').trimEnd('.')
        return if (english) s else s.replace('.', ',')
    }

    private val MONTHS_RU = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
    private val MONTHS_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    /** A history card's time: "15 декабря, 15:34" ("December 15, 15:34" in English), in [zone]. */
    fun dateTime(millis: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
        val c = java.util.Calendar.getInstance(zone).apply { timeInMillis = millis }
        val day = c.get(java.util.Calendar.DAY_OF_MONTH)
        val month = c.get(java.util.Calendar.MONTH)
        val time = String.format(Locale.US, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
        return if (english) "${MONTHS_EN[month]} $day, $time" else "$day ${MONTHS_RU[month]}, $time"
    }

    /** A file's date: [dateTime] in the year of [now], "15 декабря 2024" ("December 15, 2024") in any other. */
    fun fileDate(millis: Long, now: Long = System.currentTimeMillis(), zone: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
        val c = java.util.Calendar.getInstance(zone).apply { timeInMillis = now }
        val thisYear = c.get(java.util.Calendar.YEAR)
        c.timeInMillis = millis
        val year = c.get(java.util.Calendar.YEAR)
        if (year == thisYear) return dateTime(millis, zone)
        val day = c.get(java.util.Calendar.DAY_OF_MONTH)
        val month = c.get(java.util.Calendar.MONTH)
        return if (english) "${MONTHS_EN[month]} $day, $year" else "$day ${MONTHS_RU[month]} $year"
    }
}
