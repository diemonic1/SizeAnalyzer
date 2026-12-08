package com.lokal.discat.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * A category's size in a history card: [key] is a [Builtin]'s name or "c:" + an own category's id; [name] is the
 * standard category's English phrase (shown through t()) or the own category's name as it was then.
 */
data class CatSize(val key: String, val name: String, val bytes: Long) {
    val builtin: Builtin? get() = runCatching { Builtin.valueOf(key) }.getOrNull()

    companion object {
        fun custom(c: CustomCategory, bytes: Long) = CatSize("c:" + c.id, c.name, bytes)
        fun std(b: Builtin, bytes: Long) = CatSize(b.name, b.title, bytes)
    }
}

/**
 * The storage at one moment: a card of the history page (the user's request, 2026-12-08) with every category's
 * size at that moment, big first (records made before 2026-12-08 have none).
 */
data class Snapshot(val time: Long, val total: Long, val free: Long, val categories: List<CatSize> = emptyList()) {
    val storage: StorageNumbers get() = StorageNumbers(total, free)
}

/** The rules of the history (pure logic, tested on the JVM). */
object HistoryLog {
    /** At most this many cards: the oldest are dropped. */
    const val MAX = 100
    /** A new card no sooner than this after the last one. */
    const val MIN_INTERVAL_MS = 60_000L

    /** [list] newest first → the list with [s] on top, or [list] itself when the last card is less than a minute old. */
    fun add(list: List<Snapshot>, s: Snapshot): List<Snapshot> {
        val last = list.firstOrNull()
        if (last != null && s.time - last.time < MIN_INTERVAL_MS) return list
        return (listOf(s) + list).take(MAX)
    }

    fun toJson(list: List<Snapshot>): String = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().put("t", s.time).put("total", s.total).put("free", s.free).put("cats", JSONArray().apply {
                s.categories.forEach { c -> put(JSONObject().put("k", c.key).put("n", c.name).put("b", c.bytes)) }
            }))
        }
    }.toString()

    fun fromJson(text: String?): List<Snapshot> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching {
            val a = JSONArray(text)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val cats = o.optJSONArray("cats")?.let { c ->
                    (0 until c.length()).map { j -> c.getJSONObject(j).let { CatSize(it.getString("k"), it.getString("n"), it.getLong("b")) } }
                } ?: emptyList()
                Snapshot(o.getLong("t"), o.getLong("total"), o.getLong("free"), cats)
            }
                .sortedByDescending { it.time }
        }.getOrDefault(emptyList())
    }
}

/**
 * The history of the storage: a card every time the app has full, fresh numbers (a scan of all files has ended
 * and the storage was read with it), not more often than once a minute, at most 100, newest first.
 */
object History {
    private lateinit var sp: SharedPreferences

    var list by mutableStateOf<List<Snapshot>>(emptyList())
        private set

    fun init(context: Context) {
        sp = context.getSharedPreferences("history", Context.MODE_PRIVATE)
        list = HistoryLog.fromJson(sp.getString("list", null))
    }

    fun record(s: StorageNumbers, categories: List<CatSize>, time: Long = System.currentTimeMillis()) {
        val next = HistoryLog.add(list, Snapshot(time, s.total, s.free, categories.sortedByDescending { it.bytes }))
        if (next === list) return
        list = next
        sp.edit().putString("list", HistoryLog.toJson(next)).apply()
    }
}
